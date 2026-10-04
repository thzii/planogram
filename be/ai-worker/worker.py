import json
import time
import requests
import traceback
from kafka import KafkaConsumer
import cv2
import urllib.request
import numpy as np

from backend_client import auth_headers, fetch_planogram
from candidate_embeddings import build_candidate_embeddings
from core.config import config
from core.pipeline import AnalysisPipeline
from detector.yolo26_detector import YOLO26Detector
from recognizer.dinov2_recognizer import DinoV2Recognizer
from matcher.cosine_matcher import CosineMatcher

def download_image(url: str) -> np.ndarray:
    """Downloads an image from URL and decodes it to an OpenCV BGR array, then converts to RGB."""
    resp = urllib.request.urlopen(url)
    image = np.asarray(bytearray(resp.read()), dtype="uint8")
    image = cv2.imdecode(image, cv2.IMREAD_COLOR)
    return cv2.cvtColor(image, cv2.COLOR_BGR2RGB)

def report_result(session_id: str, status: str, payload: dict = None, error_msg: str = None):
    """Sends HTTP callback to Java Backend."""
    data = {
        "sessionId": session_id,
        "status": status,
        "aiModelVersion": "YOLO26-DINOv2-Cosine-v1",
        "processingTimeMs": 0
    }
    if payload:
        data.update(payload)
    if error_msg:
        # Attach error to a metric log or violation if backend supports it. For now just log it.
        print(f"Error for session {session_id}: {error_msg}")

    headers = {}
    try:
        headers = auth_headers()
    except Exception:
        # Do not invent credentials; callback still attempted without Bearer if unset.
        pass

    try:
        requests.post(config.BACKEND_API_URL, json=data, headers=headers, timeout=10)
    except Exception as e:
        print(f"Failed to report result to backend: {e}")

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
        enable_auto_commit=True,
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
            candidate_embeddings = build_candidate_embeddings(
                planogram, recognizer, download_image
            )
            expected_planogram = []
            
            # 3. Run Pipeline (bbox remains absolute pixel for crop/matching)
            analyzed_objects, compliance_score, kpi_results = pipeline.run(
                image, candidate_embeddings, expected_planogram
            )
            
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
                    "detectedRowIndex": 0, # Should be calculated in validation
                    "bboxX": int(round(obj.detection.bbox.x / image_width * 100)),
                    "bboxY": int(round(obj.detection.bbox.y / image_height * 100)),
                    "bboxW": int(round(obj.detection.bbox.w / image_width * 100)),
                    "bboxH": int(round(obj.detection.bbox.h / image_height * 100)),
                    "confidenceScore": obj.detection.confidence
                })
                
            payload = {
                "processingTimeMs": int((time.time() - start_time) * 1000),
                "totalComplianceScore": compliance_score,
                "complianceGrade": "A" if compliance_score > 90 else ("B" if compliance_score > 70 else "C"),
                "detectedObjects": detected_objs_payload,
                "sessionKpiResults": kpi_results
            }
            
            # 5. Report Success
            report_result(session_id, "COMPLETED", payload)
            print(f"Session {session_id} completed successfully.")
            
        except Exception as e:
            traceback.print_exc()
            report_result(session_id, "FAILED", error_msg=str(e))

if __name__ == "__main__":
    run_worker()
