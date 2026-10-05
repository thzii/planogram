"""ProductRecognizer backed by DINOv2 embeddings and cosine matching."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Callable, Sequence

import numpy as np

from candidate_embeddings import build_candidate_embeddings
from domain.models import CandidateEmbedding, DetectedObject, ProductPrediction
from matcher.base_matcher import BaseMatcher
from matcher.cosine_matcher import CosineMatcher
from recognizer.base_recognizer import BaseRecognizer
from recognizer.dinov2_recognizer import DinoV2Recognizer
from recognizer.product_recognizer import ProductRecognizer


@dataclass(frozen=True)
class DinoCosineContext:
    """Per-inspection reference embeddings used only by this implementation."""

    candidate_embeddings: Sequence[CandidateEmbedding]


class DinoCosineRecognizer(ProductRecognizer):
    """Encapsulate embedding extraction, cosine matching, and UNKNOWN logic."""

    def __init__(
        self,
        embedding_model: BaseRecognizer | None = None,
        matcher: BaseMatcher | None = None,
    ) -> None:
        self.embedding_model = embedding_model or DinoV2Recognizer()
        self.matcher = matcher or CosineMatcher()

    @property
    def threshold(self) -> float:
        return float(getattr(self.matcher, "threshold", 0.0))

    def load_model(self) -> None:
        self.embedding_model.load_model()

    def build_context(
        self,
        product_catalog: dict,
        image_loader: Callable[[str], np.ndarray],
    ) -> DinoCosineContext:
        candidates = build_candidate_embeddings(
            product_catalog,
            self.embedding_model,
            image_loader,
        )
        return DinoCosineContext(candidate_embeddings=candidates)

    def predict(
        self,
        crops: Sequence[np.ndarray],
        detections: Sequence[DetectedObject],
        context: Any = None,
    ) -> list[ProductPrediction]:
        if len(crops) != len(detections):
            raise ValueError("crops and detections must have the same length")

        if context is None:
            candidates: Sequence[CandidateEmbedding] = []
        elif isinstance(context, DinoCosineContext):
            candidates = context.candidate_embeddings
        else:
            raise TypeError("DinoCosineRecognizer requires DinoCosineContext")

        embeddings = self.embedding_model.extract_embeddings(list(crops))
        if len(embeddings) != len(detections):
            raise RuntimeError("embedding model returned an unexpected result count")

        predictions: list[ProductPrediction] = []
        for detection, embedding in zip(detections, embeddings):
            match = self.matcher.match(embedding, candidates)
            # Cosine similarity is a score, not a calibrated probability. The
            # public confidence contract is bounded to [0, 1] for downstreams.
            confidence = max(0.0, min(1.0, float(match.similarity)))
            predictions.append(
                ProductPrediction(
                    bbox=detection.bbox,
                    product_id=None if match.is_unknown else match.product_id,
                    confidence=confidence,
                    is_unknown=match.is_unknown,
                )
            )
        return predictions
