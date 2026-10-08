import json
import time
import traceback
from kafka import KafkaConsumer
from kafka.structs import TopicPartition, OffsetAndMetadata
import cv2
import urllib.request
import numpy as np

from backend_client import fetch_planogram, fetch_products, report_result, download_media
from candidate_embeddings import build_candidate_embeddings
from core.config import config
from core.pipeline import AnalysisPipeline
from core.compliance import compare_planogram
from detector.yolo26_detector import YOLO26Detector
from recognizer.dinov2_recognizer import DinoV2Recognizer
from matcher.cosine_matcher import CosineMatcher

def download_image(url: str) -> np.ndarray:
    """Downloads an image from URL and decodes it to an OpenCV BGR array, then converts to RGB."""
    image = np.asarray(bytearray(download_media(url)), dtype="uint8")
    image = cv2.imdecode(image, cv2.IMREAD_COLOR)
    return cv2.cvtColor(image, cv2.COLOR_BGR2RGB)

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
        bootstrap_servers=[config.KAFKA_BROKER],
        auto_offset_reset='earliest',
        enable_auto_commit=False,
        group_id='planogram-ai-worker',
        value_deserializer=lambda x: json.loads(x.decode('utf-8'))
    )
    
    print("Worker is ready. Waiting for messages...")
    for message in consumer:
        event = message.value
        session_id = event.get('sessionId')
        if not session_id:
            continue
            
        print(f"Processing session: {session_id}")
        start_time = time.time()
        
        try:
            # 1. Download Image
            image_url = event.get('originalImageUrl')
            if not image_url:
                raise ValueError("Image URL is missing")
                
            image = download_image(image_url)

            planogram_id = event.get("planogramId")
            if not planogram_id:
                raise ValueError("planogramId is missing")

            planogram = fetch_planogram(str(planogram_id))
            if planogram.get('planogramId') != str(planogram_id):
                raise ValueError('Planogram response identifier mismatch')
            if planogram.get('storeId') != event.get('storeId'):
                raise ValueError('Planogram store does not match the inspection')
            # The planogram-only pool cannot identify out-of-planogram products.
            # Extend the same embedding bridge with the existing tenant catalog.
            catalog = fetch_products()
            reference_pool = {p['productId']: p for p in catalog}
            reference_pool.update({p['productId']: p for p in planogram.get('products') or []})
            candidate_embeddings = build_candidate_embeddings(
                {'products': list(reference_pool.values())}, recognizer, download_image)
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
                report_result(session_id, "FAILED", error_msg=str(e))
            except Exception:
                traceback.print_exc()
                # Stop before consuming/committing later offsets after a rejected callback.
                consumer.close(autocommit=False)
                raise
            consumer.commit({TopicPartition(message.topic, message.partition): OffsetAndMetadata(message.offset + 1, '')})
            continue

        try:
            report_result(session_id, "COMPLETED", payload)
        except Exception:
            traceback.print_exc()
            # Do not overwrite a potentially persisted completion with FAILED.
            consumer.close(autocommit=False)
            raise
        consumer.commit({TopicPartition(message.topic, message.partition): OffsetAndMetadata(message.offset + 1, '')})
        print(f"Session {session_id} persisted successfully.")

if __name__ == "__main__":
    run_worker()
