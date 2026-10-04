import cv2
import numpy as np
from typing import Dict, List, Tuple
import uuid

from detector.base_detector import BaseDetector
from recognizer.base_recognizer import BaseRecognizer
from matcher.base_matcher import BaseMatcher
from domain.models import AnalyzedObject, DetectedObject, RecognitionResult

class AnalysisPipeline:
    """
    End-to-End Analysis Pipeline connecting YOLO26, DINOv2, Product Matching, and Validation.
    """
    def __init__(self, detector: BaseDetector, recognizer: BaseRecognizer, matcher: BaseMatcher):
        self.detector = detector
        self.recognizer = recognizer
        self.matcher = matcher
        
    def _crop_image(self, image: np.ndarray, bbox) -> np.ndarray:
        # Prevent out-of-bounds
        h, w = image.shape[:2]
        x1 = max(0, bbox.x)
        y1 = max(0, bbox.y)
        x2 = min(w, bbox.x + bbox.w)
        y2 = min(h, bbox.y + bbox.h)
        return image[y1:y2, x1:x2]

    def run(self, 
            image: np.ndarray, 
            candidate_embeddings: Dict[str, List[float]], 
            expected_planogram_data: List[dict]) -> Tuple[List[AnalyzedObject], float, List[dict]]:
        """
        Runs the end-to-end pipeline.
        
        Args:
            image (np.ndarray): The input shelf image.
            candidate_embeddings (Dict[str, List[float]]): Pre-fetched candidate product embeddings.
            expected_planogram_data (List[dict]): Pre-fetched planogram expectations.
            
        Returns:
            Tuple containing:
            - List of AnalyzedObject
            - total_compliance_score
            - List of kpi violations/results
        """
        # 1. Detection
        detections: List[DetectedObject] = self.detector.detect(image)
        if not detections:
            return [], 0.0, [{"kpiType": "EMPTY_SHELF", "score": 0.0, "violationCount": 1, "violationDetails": []}]

        # 2. Cropping
        crops = []
        for det in detections:
            crops.append(self._crop_image(image, det.bbox))

        # 3. Recognition (Embedding extraction)
        embeddings = self.recognizer.extract_embeddings(crops)

        # 4. Matching & Traceability
        analyzed_objects: List[AnalyzedObject] = []
        for i, det in enumerate(detections):
            det_id = str(uuid.uuid4())
            emb = embeddings[i]
            # Matcher handles missing candidates gracefully
            recognition = self.matcher.match(emb, candidate_embeddings)
            
            analyzed_objects.append(
                AnalyzedObject(
                    detection_id=det_id,
                    detection=det,
                    embedding=emb,
                    recognition=recognition
                )
            )

        # 5. Planogram Validation (Simplified Stub)
        # Sort objects by Y (rows) and X (columns) to assign detectedRowIndex
        analyzed_objects.sort(key=lambda obj: (obj.detection.bbox.y, obj.detection.bbox.x))
        
        # Calculate Compliance Score (Mock logic for illustration)
        total_matched = sum(1 for obj in analyzed_objects if not obj.recognition.is_unknown)
        total_compliance_score = (total_matched / len(analyzed_objects)) * 100 if analyzed_objects else 0.0
        
        # Mock KPI Results
        session_kpi_results = [
            {
                "kpiType": "SHARE_OF_SHELF",
                "score": total_compliance_score,
                "violationCount": len(analyzed_objects) - total_matched,
                "violationDetail": [
                    {
                        "issueType": "FOREIGN_PRODUCT",
                        "issueDescription": "Unknown product detected",
                        "causedByObjectId": obj.detection_id
                    } for obj in analyzed_objects if obj.recognition.is_unknown
                ]
            }
        ]

        return analyzed_objects, total_compliance_score, session_kpi_results
