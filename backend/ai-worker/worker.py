import json
import time
import traceback
from kafka import KafkaConsumer
from kafka.structs import TopicPartition, OffsetAndMetadata
import cv2
import urllib.request
import numpy as np

from backend_client import (download_media, fetch_candidate_embeddings,
                            report_embedding_result, report_result)
from candidate_embeddings import parse_persisted_candidates, require_usable_candidates
from core.config import config
from core.pipeline import AnalysisPipeline
from core.compliance import compare_planogram
from detector.yolo26_detector import YOLO26Detector
from recognizer.dinov2_recognizer import DinoV2Recognizer
from matcher.cosine_matcher import CosineMatcher

def download_image(url: str, org_id: str) -> np.ndarray:
    """Downloads an image from URL and decodes it to an OpenCV BGR array, then converts to RGB."""
    image = np.asarray(bytearray(download_media(url, org_id)), dtype="uint8")
    image = cv2.imdecode(image, cv2.IMREAD_COLOR)
    if image is None:
        raise ValueError("Image could not be decoded")
    return cv2.cvtColor(image, cv2.COLOR_BGR2RGB)


def planogram_input_for_event(event: dict) -> dict:
    """Use the immutable creation-time snapshot carried by the tenant-scoped job."""
    snapshot = event.get("inspectionSnapshot")
    if snapshot is None:
        raise ValueError("Inspection job is missing inspectionSnapshot; recreate this legacy job")
    if not isinstance(snapshot, dict) or snapshot.get("snapshotVersion") != "inspection-snapshot-v1":
        raise ValueError("Inspection snapshot version is unsupported")
    if snapshot.get("planogramId") != event.get("planogramId") or snapshot.get("storeId") != event.get("storeId"):
        raise ValueError("Inspection snapshot identifiers do not match the event")
    products = snapshot.get("products")
    layout = snapshot.get("layout")
    if not isinstance(products, list) or any(
            not isinstance(item, dict) or not item.get("productId") for item in products):
        raise ValueError("Inspection snapshot products are invalid")
    if not isinstance(layout, dict):
        raise ValueError("Inspection snapshot layout is invalid")
    return {
        "planogramId": snapshot.get("planogramId"),
        "storeId": snapshot.get("storeId"),
        "code": snapshot.get("planogramCode"),
        "name": snapshot.get("planogramName"),
        "zoneCode": snapshot.get("zoneCode"),
        "zoneName": snapshot.get("zoneName"),
        "layout": layout,
        "products": products,
        "competitorProducts": snapshot.get("competitorProductIds") or [],
        "kpiRules": snapshot.get("kpiRules") or {},
        "targetMetrics": snapshot.get("targetMetrics") or {},
    }


def _embedding_contract(event: dict) -> dict:
    contract = {
        "model_name": event.get("modelName"),
        "model_version": event.get("modelVersion"),
        "embedding_type": event.get("embeddingType"),
        "preprocessing_version": event.get("preprocessingVersion"),
    }
    expected = {
        "model_name": config.RECOGNIZER_MODEL_NAME,
        "model_version": config.RECOGNIZER_MODEL_VERSION,
        "embedding_type": config.RECOGNIZER_EMBEDDING_TYPE,
        "preprocessing_version": config.RECOGNIZER_PREPROCESSING_VERSION,
    }
    if contract != expected or event.get("vectorDimension") != config.RECOGNIZER_VECTOR_DIMENSION:
        raise ValueError("Embedding job model contract is incompatible with this worker")
    return contract


def process_embedding_event(event: dict, recognizer: DinoV2Recognizer) -> None:
    """Generate one real embedding and report READY/FAILED using the event's contract."""
    embedding_id = event.get("embeddingId")
    org_id = event.get("orgId")
    if not embedding_id:
        raise ValueError("Embedding job is missing embeddingId")
    if not isinstance(org_id, str) or not org_id.strip():
        raise ValueError("Embedding job is missing orgId")
    contract = {
        "model_name": event.get("modelName"),
        "model_version": event.get("modelVersion"),
        "embedding_type": event.get("embeddingType"),
        "preprocessing_version": event.get("preprocessingVersion"),
    }
    try:
        contract = _embedding_contract(event)
        image_url = event.get("imageUrl")
        if not image_url:
            raise ValueError("Embedding job is missing imageUrl")
        embeddings = recognizer.extract_embeddings([download_image(image_url, org_id)])
        if len(embeddings) != 1:
            raise ValueError("Recognizer did not return exactly one embedding")
        vector = np.asarray(embeddings[0], dtype=np.float64)
        if vector.ndim != 1 or vector.size != config.RECOGNIZER_VECTOR_DIMENSION:
            raise ValueError("Generated embedding dimension mismatch")
        if not np.all(np.isfinite(vector)) or not np.isclose(np.linalg.norm(vector), 1.0, atol=0.01):
            raise ValueError("Generated embedding is invalid or not L2-normalized")
    except Exception as error:
        # A rejected FAILED callback propagates so Kafka does not commit this job.
        report_embedding_result(embedding_id, "FAILED", org_id, failure_reason=str(error), **contract)
        return
    # Do not convert a callback/network failure into a generation failure. Leaving
    # the offset uncommitted lets the idempotent READY callback be retried.
    report_embedding_result(embedding_id, "READY", org_id, vector=vector.tolist(), **contract)

def run_worker():
    print("Initializing AI Pipeline models...")
    detector = YOLO26Detector()
    detector.load_model()
    
    recognizer = DinoV2Recognizer()
    recognizer.load_model()
    
    matcher = CosineMatcher()
    
    pipeline = AnalysisPipeline(detector, recognizer, matcher)
    
    print(f"Connecting to Kafka broker at {config.KAFKA_BROKER}...")
    consumer = KafkaConsumer(
        config.KAFKA_TOPIC,
        config.KAFKA_EMBEDDING_TOPIC,
        bootstrap_servers=[config.KAFKA_BROKER],
        auto_offset_reset='earliest',
        enable_auto_commit=False,
        group_id=config.KAFKA_CONSUMER_GROUP,
        value_deserializer=lambda x: json.loads(x.decode('utf-8'))
    )
    
    print("Worker is ready. Waiting for messages...")
    for message in consumer:
        event = message.value
        if event.get("eventType") == "PRODUCT_IMAGE_EMBEDDING":
            try:
                process_embedding_event(event, recognizer)
            except Exception:
                traceback.print_exc()
                consumer.close(autocommit=False)
                raise
            consumer.commit({TopicPartition(message.topic, message.partition): OffsetAndMetadata(message.offset + 1, '')})
            print(f"Embedding {event.get('embeddingId')} persisted successfully.")
            continue
        session_id = event.get('sessionId')
        if not session_id:
            continue
        org_id = event.get('orgId')
        if not isinstance(org_id, str) or not org_id.strip():
            raise ValueError('Inspection job is missing orgId')
            
        print(f"Processing session: {session_id}")
        start_time = time.time()
        
        try:
            # 1. Download Image
            image_url = event.get('originalImageUrl')
            if not image_url:
                raise ValueError("Image URL is missing")
                
            image = download_image(image_url, org_id)

            planogram_id = event.get("planogramId")
            planogram = planogram_input_for_event(event)
            if planogram.get('planogramId') != str(planogram_id):
                raise ValueError('Planogram response identifier mismatch')
            if planogram.get('storeId') != event.get('storeId'):
                raise ValueError('Planogram store does not match the inspection')
            reference_pool = {p['productId']: p for p in planogram.get('products') or []}
            candidate_embeddings = require_usable_candidates(
                parse_persisted_candidates(fetch_candidate_embeddings(org_id)))
            # Geometry and comparison use original pixel boxes, not rounded percentages.
            analyzed_objects = pipeline.analyze(image, candidate_embeddings)
            compliance, placements, compliance_score, recognition_score, kpi_results = compare_planogram(
                planogram, pipeline.comparison_detections(analyzed_objects), candidate_embeddings)
            missing_catalog = set(reference_pool) - set(candidate_embeddings)
            if missing_catalog:
                compliance['limitations'].append('Some catalog products lack usable references; unrecognized extras remain unknown.')
            for product_result in compliance['products']:
                product_result['productName'] = reference_pool.get(product_result['productId'], {}).get('productName')
            
            # 4. Format Output for AiResultRequest
            # Convert bbox pixel → percentage at callback boundary only.
            # Backend DetectedObject.bbox* is Integer; Frontend Results.tsx renders as %.
            image_height, image_width = image.shape[:2]
            detected_objs_payload = []
            for obj in analyzed_objects:
                detected_objs_payload.append({
                    "objectID": obj.detection_id,
                    "productID": obj.recognition.product_id,
                    "objectType": obj.detection.class_name,
                    **placements[obj.detection_id],
                    "recognitionSimilarity": obj.recognition.similarity,
                    "bboxX": int(round(obj.detection.bbox.x / image_width * 100)),
                    "bboxY": int(round(obj.detection.bbox.y / image_height * 100)),
                    "bboxW": int(round(obj.detection.bbox.w / image_width * 100)),
                    "bboxH": int(round(obj.detection.bbox.h / image_height * 100)),
                    "confidenceScore": obj.detection.confidence
                })
                
            payload = {
                "processingTimeMs": int((time.time() - start_time) * 1000),
                "totalComplianceScore": compliance_score,
                "complianceGrade": None, # No authoritative grade thresholds exist.
                "recognitionScore": recognition_score,
                "complianceResult": compliance,
                "mediaAsset": {"imageWidth": image_width, "imageHeight": image_height},
                "detectedObjects": detected_objs_payload,
                "sessionKpiResults": kpi_results
            }
            
        except Exception as e:
            traceback.print_exc()
            try:
                report_result(session_id, "FAILED", org_id, error_msg=str(e))
            except Exception:
                traceback.print_exc()
                # Stop before consuming/committing later offsets after a rejected callback.
                consumer.close(autocommit=False)
                raise
            consumer.commit({TopicPartition(message.topic, message.partition): OffsetAndMetadata(message.offset + 1, '')})
            continue

        try:
            report_result(session_id, "COMPLETED", org_id, payload)
        except Exception:
            traceback.print_exc()
            # Do not overwrite a potentially persisted completion with FAILED.
            consumer.close(autocommit=False)
            raise
        consumer.commit({TopicPartition(message.topic, message.partition): OffsetAndMetadata(message.offset + 1, '')})
        print(f"Session {session_id} persisted successfully.")

if __name__ == "__main__":
    run_worker()
