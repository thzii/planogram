import logging
from pathlib import Path
from typing import List, Union

import numpy as np
import torch
from ultralytics import YOLO

from detector.base_detector import BaseDetector
from domain.models import DetectedObject, BoundingBox
from core.config import config

logger = logging.getLogger(__name__)


def resolve_detector_device(requested_device: str) -> str:
    requested = requested_device.strip().lower()
    if requested in {"", "auto"}:
        return "cuda" if torch.cuda.is_available() else "cpu"
    if requested == "cuda" and not torch.cuda.is_available():
        logger.warning("CUDA requested for detector but unavailable; falling back to CPU")
        return "cpu"
    if requested == "mps":
        mps = getattr(torch.backends, "mps", None)
        if mps is None or not mps.is_available():
            logger.warning("MPS requested for detector but unavailable; falling back to CPU")
            return "cpu"
    if requested not in {"cpu", "cuda", "mps"}:
        raise ValueError(
            f"Unsupported DETECTOR_DEVICE={requested_device!r}. "
            "Use auto, cpu, cuda, or mps."
        )
    return requested


class YOLO26Detector(BaseDetector):
    """
    YOLO26 implementation of the BaseDetector using Ultralytics API.
    """
    def __init__(self):
        self.model = None
        self.model_path: Path | None = None
        self.device = resolve_detector_device(config.DETECTOR_DEVICE)

    def load_model(self) -> None:
        """
        Loads the YOLO26 model using configuration from core.config.
        """
        if self.model is not None:
            logger.info("Detector already loaded; reusing %s", self.model_path)
            return

        model_path = Path(config.DETECTOR_MODEL_PATH)
        if not model_path.is_file():
            raise FileNotFoundError(
                f"Detector model not found: {model_path}. "
                "Set DETECTOR_MODEL_PATH or place the model at "
                f"{model_path}."
            )

        logger.info("Loading detector model: %s", model_path)
        logger.info("Detector device: %s", self.device)
        try:
            self.model = YOLO(str(model_path))
        except Exception as exc:
            raise RuntimeError(
                f"Failed to load detector model from {model_path}: {exc}"
            ) from exc
        self.model_path = model_path
        logger.info("Detector loaded: %s", model_path)

    def detect(self, image: Union[np.ndarray, str]) -> List[DetectedObject]:
        """
        Runs YOLO26 inference on the provided image.
        """
        if self.model is None:
            raise RuntimeError("Model is not loaded. Call load_model() first.")

        # Run inference using Ultralytics API with configuration parameters
        results = self.model.predict(
            source=image,
            conf=config.DETECTOR_CONF_THRESHOLD,
            imgsz=config.DETECTOR_IMAGE_SIZE,
            device=self.device,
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
