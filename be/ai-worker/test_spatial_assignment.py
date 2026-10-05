"""Unit and pipeline tests for geometry-only row/order assignment."""
from __future__ import annotations

import unittest
from unittest.mock import MagicMock

import numpy as np

from core.pipeline import AnalysisPipeline
from core.spatial_assignment import SpatialAssigner
from domain.models import (
    AnalyzedObject,
    BoundingBox,
    DetectedObject,
    ProductPrediction,
)
from recognizer.product_recognizer import ProductRecognizer
from worker import map_detected_objects


def detected(x: int, y: int, width: int = 20, height: int = 40) -> DetectedObject:
    return DetectedObject(
        bbox=BoundingBox(x=x, y=y, w=width, h=height),
        confidence=0.9,
        class_id=0,
        class_name="product",
    )


class SpatialAssignerTest(unittest.TestCase):
    def setUp(self) -> None:
        self.assigner = SpatialAssigner(center_y_factor=0.5)

    def test_one_row_is_ordered_left_to_right(self):
        positions = self.assigner.assign(
            [detected(300, 80), detected(100, 80), detected(200, 80)]
        )

        self.assertEqual(
            [(item.detected_row, item.detected_order) for item in positions],
            [(1, 3), (1, 1), (1, 2)],
        )

    def test_two_rows_are_numbered_top_to_bottom(self):
        positions = self.assigner.assign(
            [
                detected(300, 80),
                detected(100, 280),
                detected(100, 80),
                detected(200, 280),
                detected(200, 80),
            ]
        )

        self.assertEqual(
            [(item.detected_row, item.detected_order) for item in positions],
            [(1, 3), (2, 1), (1, 1), (2, 2), (1, 2)],
        )

    def test_slight_center_y_variation_stays_in_one_row(self):
        # center_y values are 100, 108, and 96.
        positions = self.assigner.assign(
            [detected(100, 80), detected(200, 88), detected(300, 76)]
        )

        self.assertEqual([item.detected_row for item in positions], [1, 1, 1])

    def test_distinct_center_y_values_create_two_rows(self):
        positions = self.assigner.assign(
            [detected(100, 80), detected(200, 90), detected(100, 280), detected(200, 290)]
        )

        self.assertEqual([item.detected_row for item in positions], [1, 1, 2, 2])

    def test_empty_detections_return_empty_positions(self):
        self.assertEqual(self.assigner.assign([]), [])

    def test_single_detection_is_row_one_order_one(self):
        position = self.assigner.assign([detected(100, 80)])[0]

        self.assertEqual((position.detected_row, position.detected_order), (1, 1))

    def test_different_box_heights_can_share_a_row(self):
        # Boxes overlap the same shelf area with centers 100 and 110.
        positions = self.assigner.assign(
            [detected(100, 50, height=100), detected(200, 85, height=50)]
        )

        self.assertEqual([item.detected_row for item in positions], [1, 1])

    def test_equal_horizontal_positions_use_original_order_as_tie_breaker(self):
        positions = self.assigner.assign([detected(100, 80), detected(100, 80)])

        self.assertEqual([item.detected_order for item in positions], [1, 2])


class FakeRecognizer(ProductRecognizer):
    def predict(self, crops, detections, context=None):
        return [
            ProductPrediction(
                bbox=item.bbox,
                product_id=f"SKU_{index + 1}",
                confidence=0.9,
                is_unknown=False,
            )
            for index, item in enumerate(detections)
        ]


class SpatialPipelineIntegrationTest(unittest.TestCase):
    def test_fake_detector_and_recognizer_produce_product_and_spatial_fields(self):
        detector = MagicMock()
        detector.detect.return_value = [
            detected(200, 80),
            detected(100, 280),
            detected(100, 80),
        ]
        pipeline = AnalysisPipeline(detector, FakeRecognizer(), SpatialAssigner(0.5))

        objects = pipeline.run(
            np.zeros((400, 400, 3), dtype=np.uint8),
            None,
            [],
        )

        self.assertEqual(
            [
                (
                    item.prediction.product_id,
                    item.prediction.bbox.x,
                    item.detected_row,
                    item.detected_order,
                )
                for item in objects
            ],
            [
                ("SKU_3", 100, 1, 1),
                ("SKU_1", 200, 1, 2),
                ("SKU_2", 100, 2, 1),
            ],
        )

    def test_callback_mapping_uses_assigned_row_and_order(self):
        detection = detected(10, 20)
        analyzed = AnalyzedObject(
            detection_id="object-1",
            detection=detection,
            prediction=ProductPrediction(
                bbox=detection.bbox,
                product_id="SKU_001",
                confidence=0.8,
                is_unknown=False,
            ),
            detected_row=2,
            detected_order=3,
        )

        payload = map_detected_objects([analyzed], (100, 200, 3))[0]

        self.assertEqual(payload["detectedRowIndex"], 2)
        self.assertEqual(payload["detectedOrder"], 3)


if __name__ == "__main__":
    unittest.main()
