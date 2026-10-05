import numpy as np
from typing import Any, List, Sequence
import uuid

from detector.base_detector import BaseDetector
from recognizer.product_recognizer import ProductRecognizer
from domain.models import AnalyzedObject, DetectedObject, ExpectedProduct
from core.config import config
from core.spatial_assignment import SpatialAssigner

class AnalysisPipeline:
    """
    Detection and downstream analysis over a stable product-recognition contract.
    """
    def __init__(
        self,
        detector: BaseDetector,
        recognizer: ProductRecognizer,
        spatial_assigner: SpatialAssigner | None = None,
    ):
        self.detector = detector
        self.recognizer = recognizer
        self.spatial_assigner = spatial_assigner or SpatialAssigner(
            config.ROW_GROUPING_CENTER_Y_FACTOR
        )
        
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
            recognition_context: Any,
            expected_planogram_data: Sequence[ExpectedProduct],
    ) -> List[AnalyzedObject]:
        """
        Runs the end-to-end pipeline.
        
        Args:
            image (np.ndarray): The input shelf image.
            recognition_context: Opaque context interpreted only by the recognizer.
            expected_planogram_data: Normalized expectations reserved for the
                comparison layer. The detector/recognizer never uses them.
            
        Returns:
            List of analyzed detections. Compliance is calculated separately
            from the comparator output.
        """
        # 1. Detection
        detections: List[DetectedObject] = self.detector.detect(image)
        if not detections:
            return []

        # 2. Cropping
        crops = []
        for det in detections:
            crops.append(self._crop_image(image, det.bbox))

        # 3. Recognition. DINOv2/cosine details stay behind ProductRecognizer.
        predictions = self.recognizer.predict(crops, detections, recognition_context)
        if len(predictions) != len(detections):
            raise RuntimeError("recognizer returned an unexpected prediction count")

        # 4. Spatial assignment, independent from expected planogram positions.
        spatial_positions = self.spatial_assigner.assign(detections)
        if len(spatial_positions) != len(detections):
            raise RuntimeError("spatial assigner returned an unexpected result count")

        # 5. Traceability
        analyzed_objects: List[AnalyzedObject] = []
        for det, prediction, position in zip(
            detections,
            predictions,
            spatial_positions,
        ):
            det_id = str(uuid.uuid4())
            analyzed_objects.append(
                AnalyzedObject(
                    detection_id=det_id,
                    detection=det,
                    prediction=prediction,
                    detected_row=position.detected_row,
                    detected_order=position.detected_order,
                )
            )

        analyzed_objects.sort(
            key=lambda obj: (
                obj.detected_row or 0,
                obj.detected_order or 0,
                obj.detection_id,
            )
        )
        
        return analyzed_objects
