"""Stable product-recognition contract used by the analysis pipeline.

The detector maps an image to bounding boxes. A ProductRecognizer maps the
corresponding product crops to ProductPrediction objects. The current runtime
uses DINOv2 plus cosine matching, but a future GCD implementation can implement
this contract without changing the pipeline or backend callback mapper.
"""
from abc import ABC, abstractmethod
from typing import Any, Sequence

import numpy as np

from domain.models import DetectedObject, ProductPrediction


class ProductRecognizer(ABC):
    """Recognize a batch of detected product crops."""

    @abstractmethod
    def predict(
        self,
        crops: Sequence[np.ndarray],
        detections: Sequence[DetectedObject],
        context: Any = None,
    ) -> list[ProductPrediction]:
        """Return one prediction for each crop/detection pair, in input order."""
