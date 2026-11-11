import uuid
from typing import Dict, List, Tuple

import numpy as np

from core.compliance import compare_planogram
from detector.base_detector import BaseDetector
from domain.models import AnalyzedObject, DetectedObject
from matcher.base_matcher import BaseMatcher
from recognizer.base_recognizer import BaseRecognizer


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

    def run(
        self,
        image: np.ndarray,
        candidate_embeddings: Dict[str, List[float]],
        expected_planogram_data: List[dict],
    ) -> Tuple[List[AnalyzedObject], float | None, List[dict]]:
        """Keep the existing three-part interface, with real quantity comparison."""
        objects = self.analyze(image, candidate_embeddings)
        _, _, score, _, kpis = compare_planogram(
            {"products": expected_planogram_data},
            self.comparison_detections(objects),
            candidate_embeddings,
        )
        return objects, score, kpis

    @staticmethod
    def comparison_detections(objects):
        return [
            {
                "objectID": obj.detection_id,
                "productID": None if obj.recognition.is_unknown else obj.recognition.product_id,
                "bbox": obj.detection.bbox.model_dump(),
                "recognitionSimilarity": obj.recognition.similarity,
                "detectorConfidence": obj.detection.confidence,
            }
            for obj in objects
        ]

    def analyze(
        self, image: np.ndarray, candidate_embeddings: Dict[str, List[float]]
    ) -> List[AnalyzedObject]:
        """Detect, crop, embed and match, keeping original pixel geometry."""
        # 1. Detection
        detections: List[DetectedObject] = self.detector.detect(image)
        if not detections:
            return []

        # 2. Cropping
        crops = []
        for det in detections:
            crop = self._crop_image(image, det.bbox)
            if crop.size == 0:
                raise ValueError("Detection produced an empty image crop")
            crops.append(crop)

        # 3. Recognition (Embedding extraction)
        embeddings = self.recognizer.extract_embeddings(crops)
        if len(embeddings) != len(detections):
            raise ValueError("Recognizer did not return one embedding per detection")

        # 4. Matching & Traceability
        analyzed_objects: List[AnalyzedObject] = []
        for i, det in enumerate(detections):
            det_id = str(uuid.uuid4())
            emb = embeddings[i]
            # Matcher handles missing candidates gracefully
            recognition = self.matcher.match(emb, candidate_embeddings)

            analyzed_objects.append(
                AnalyzedObject(
                    detection_id=det_id, detection=det, embedding=emb, recognition=recognition
                )
            )

        return analyzed_objects
