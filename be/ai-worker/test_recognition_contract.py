"""Tests for the implementation-independent product-recognition contract."""
from __future__ import annotations

import unittest
from unittest.mock import MagicMock

import numpy as np

from core.pipeline import AnalysisPipeline
from domain.models import (
    AnalyzedObject,
    BoundingBox,
    CandidateEmbedding,
    DetectedObject,
    ProductPrediction,
)
from matcher.cosine_matcher import CosineMatcher
from recognizer.dino_cosine_recognizer import (
    DinoCosineContext,
    DinoCosineRecognizer,
)
from recognizer.product_recognizer import ProductRecognizer
from worker import map_detected_objects


def detection(x: int, y: int) -> DetectedObject:
    return DetectedObject(
        bbox=BoundingBox(x=x, y=y, w=20, h=30),
        confidence=0.95,
        class_id=0,
        class_name="product",
    )


def candidate(
    product_id: str,
    reference_id: str,
    embedding: list[float],
) -> CandidateEmbedding:
    return CandidateEmbedding(
        product_id=product_id,
        reference_image_id=reference_id,
        image_url=f"https://cdn.example/{reference_id}.jpg",
        embedding=embedding,
    )


class DinoCosineRecognizerTest(unittest.TestCase):
    def test_known_product_maps_to_standard_prediction(self):
        recognizer = self._recognizer([[1.0, 0.0]])

        predictions = recognizer.predict(
            [self._crop()],
            [detection(1, 2)],
            DinoCosineContext([candidate("SKU_001", "ref-1", [1.0, 0.0])]),
        )

        prediction = predictions[0]
        self.assertEqual(prediction.product_id, "SKU_001")
        self.assertFalse(prediction.is_unknown)
        self.assertAlmostEqual(prediction.confidence, 1.0)

    def test_below_threshold_is_unknown_with_score_preserved(self):
        recognizer = self._recognizer([[0.5, 0.8660254]])

        prediction = recognizer.predict(
            [self._crop()],
            [detection(1, 2)],
            DinoCosineContext([candidate("SKU_001", "ref-1", [1.0, 0.0])]),
        )[0]

        self.assertIsNone(prediction.product_id)
        self.assertTrue(prediction.is_unknown)
        self.assertAlmostEqual(prediction.confidence, 0.5)

    def test_empty_candidates_produce_unknown_without_crashing(self):
        recognizer = self._recognizer([[1.0, 0.0]])

        prediction = recognizer.predict(
            [self._crop()],
            [detection(1, 2)],
            DinoCosineContext([]),
        )[0]

        self.assertIsNone(prediction.product_id)
        self.assertTrue(prediction.is_unknown)
        self.assertEqual(prediction.confidence, 0.0)

    def test_multiple_detections_preserve_count_order_and_bbox(self):
        recognizer = self._recognizer([[1.0, 0.0], [0.0, 1.0]])
        detections = [detection(10, 20), detection(30, 40)]

        predictions = recognizer.predict(
            [self._crop(), self._crop()],
            detections,
            DinoCosineContext(
                [
                    candidate("SKU_001", "ref-1", [1.0, 0.0]),
                    candidate("SKU_002", "ref-2", [0.0, 1.0]),
                ]
            ),
        )

        self.assertEqual(len(predictions), 2)
        self.assertEqual([item.product_id for item in predictions], ["SKU_001", "SKU_002"])
        self.assertEqual(predictions[0].bbox, detections[0].bbox)
        self.assertEqual(predictions[1].bbox, detections[1].bbox)

    def test_multi_reference_score_uses_best_similarity_per_product(self):
        recognizer = self._recognizer([[0.0, 1.0]])

        prediction = recognizer.predict(
            [self._crop()],
            [detection(1, 2)],
            DinoCosineContext(
                [
                    candidate("SKU_A", "a1", [1.0, 0.0]),
                    candidate("SKU_A", "a2", [0.2, 0.98]),
                    candidate("SKU_A", "a3", [0.0, 1.0]),
                    candidate("SKU_B", "b1", [0.6, 0.8]),
                    candidate("SKU_B", "b2", [0.8, 0.6]),
                ]
            ),
        )[0]

        self.assertEqual(prediction.product_id, "SKU_A")
        self.assertFalse(prediction.is_unknown)
        self.assertAlmostEqual(prediction.confidence, 1.0)

    def test_multi_reference_best_score_below_threshold_is_unknown(self):
        recognizer = self._recognizer([[0.0, 1.0]])

        prediction = recognizer.predict(
            [self._crop()],
            [detection(1, 2)],
            DinoCosineContext(
                [
                    candidate("SKU_A", "a1", [1.0, 0.0]),
                    candidate("SKU_A", "a2", [0.85, 0.5267827]),
                ]
            ),
        )[0]

        self.assertIsNone(prediction.product_id)
        self.assertTrue(prediction.is_unknown)
        self.assertAlmostEqual(prediction.confidence, 0.5267827)

    @staticmethod
    def _recognizer(embeddings: list[list[float]]) -> DinoCosineRecognizer:
        embedding_model = MagicMock()
        embedding_model.extract_embeddings.return_value = embeddings
        return DinoCosineRecognizer(embedding_model, CosineMatcher())

    @staticmethod
    def _crop() -> np.ndarray:
        return np.zeros((8, 8, 3), dtype=np.uint8)


class FakeRecognizer(ProductRecognizer):
    def __init__(self) -> None:
        self.received_context = None

    def predict(self, crops, detections, context=None):
        self.received_context = context
        return [
            ProductPrediction(
                bbox=item.bbox,
                product_id="FAKE_SKU",
                confidence=0.75,
                is_unknown=False,
            )
            for item in detections
        ]


class PipelineIndependenceTest(unittest.TestCase):
    def test_pipeline_works_with_non_dino_non_cosine_recognizer(self):
        detector = MagicMock()
        detector.detect.return_value = [detection(5, 7)]
        recognizer = FakeRecognizer()
        pipeline = AnalysisPipeline(detector, recognizer)
        context = object()

        objects = pipeline.run(
            np.zeros((64, 64, 3), dtype=np.uint8),
            context,
            [],
        )

        self.assertIs(recognizer.received_context, context)
        self.assertEqual(objects[0].prediction.product_id, "FAKE_SKU")


class BackendMappingTest(unittest.TestCase):
    def test_unknown_prediction_maps_to_compatible_backend_payload(self):
        detected = detection(10, 20)
        analyzed = AnalyzedObject(
            detection_id="object-1",
            detection=detected,
            prediction=ProductPrediction(
                bbox=detected.bbox,
                product_id=None,
                confidence=0.42,
                is_unknown=True,
            ),
        )

        payload = map_detected_objects([analyzed], (100, 200, 3))[0]

        self.assertEqual(payload["productID"], "UNKNOWN")
        self.assertEqual(payload["confidenceScore"], 0.42)
        self.assertEqual(
            [payload["bboxX"], payload["bboxY"], payload["bboxW"], payload["bboxH"]],
            [5, 20, 10, 30],
        )


if __name__ == "__main__":
    unittest.main()
