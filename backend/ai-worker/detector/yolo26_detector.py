from typing import List, Union
import numpy as np
from ultralytics import YOLO

from detector.base_detector import BaseDetector
from domain.models import DetectedObject, BoundingBox
from core.config import config

class YOLO26Detector(BaseDetector):
    """
    YOLO26 implementation of the BaseDetector using Ultralytics API.
    """
    def __init__(self):
        self.model = None

    def load_model(self) -> None:
        """
        Loads the YOLO26 model using configuration from core.config.
        """
        # Initialize the YOLO model from Ultralytics API
        self.model = YOLO(config.DETECTOR_MODEL_PATH)

    @staticmethod
    def _to_ultralytics_bgr(image: Union[np.ndarray, str]) -> Union[np.ndarray, str]:
        """Convert the worker's RGB ndarray contract to Ultralytics' BGR contract."""
        if isinstance(image, str):
            return image
        if not isinstance(image, np.ndarray) or image.ndim != 3 or image.shape[2] != 3:
            raise ValueError("Detector expects an RGB HxWx3 image or an image path")
        # Ultralytics treats ndarray input as OpenCV/BGR and converts it to RGB
        # internally. Passing our RGB download directly used to swap R/B twice.
        return np.ascontiguousarray(image[:, :, ::-1])

    def detect(self, image: Union[np.ndarray, str]) -> List[DetectedObject]:
        """
        Runs YOLO26 inference on the provided image.
        """
        if self.model is None:
            raise RuntimeError("Model is not loaded. Call load_model() first.")

        # Run inference using Ultralytics API with configuration parameters
        results = self.model.predict(
            source=self._to_ultralytics_bgr(image),
            conf=config.DETECTOR_CONF_THRESHOLD,
            imgsz=config.DETECTOR_IMAGE_SIZE,
            device=config.DETECTOR_DEVICE,
            verbose=False
        )

        detected_objects: List[DetectedObject] = []
        
        # Parse Ultralytics Results object
        for result in results:
            boxes = result.boxes
            if boxes is None:
                continue
                
            for box in boxes:
                # Get xywh format: center x, center y, width, height (Wait, we need top-left for xywh, Ultralytics provides xywh (center) and xywhn, xyxy)
                # To match Java Backend BBox_X (top left), BBox_Y (top left), BBox_W, BBox_H:
                # We should use xyxy and convert to top-left x, y, w, h
                x1, y1, x2, y2 = box.xyxy[0].tolist()
                w = x2 - x1
                h = y2 - y1
                
                confidence = float(box.conf[0])
                class_id = int(box.cls[0])
                class_name = result.names[class_id]
                
                detected_objects.append(
                    DetectedObject(
                        bbox=BoundingBox(
                            x=int(x1),
                            y=int(y1),
                            w=int(w),
                            h=int(h)
                        ),
                        confidence=confidence,
                        class_id=class_id,
                        class_name=class_name
                    )
                )

        return detected_objects
