"""Tests for deterministic expected-vs-detected planogram comparison."""
from __future__ import annotations

import unittest
from collections import Counter
from unittest.mock import MagicMock

import numpy as np

from core.pipeline import AnalysisPipeline
from core.planogram_comparison import LayoutComparator, normalize_expected_products
from core.spatial_assignment import SpatialAssigner
from domain.models import (
    AnalyzedObject,
    BoundingBox,
    ComplianceStatus,
    DetectedObject,
    ExpectedProduct,
    ProductPrediction,
)
from recognizer.product_recognizer import ProductRecognizer
from worker import map_comparison_results


def expected(product_id: str, row: int, order: int, suffix: str = "") -> ExpectedProduct:
    return ExpectedProduct(
        slot_id=f"{row}:{order}:{product_id}:{suffix}",
        product_id=product_id,
        expected_row=row,
        expected_order=order,
    )


def analyzed(
    product_id: str | None,
    row: int,
    order: int,
    *,
    unknown: bool = False,
) -> AnalyzedObject:
    bbox = BoundingBox(x=order * 20, y=row * 50, w=10, h=20)
    detection = DetectedObject(
        bbox=bbox,
        confidence=0.9,
        class_id=0,
        class_name="product",
    )
    return AnalyzedObject(
        detection_id=f"detected:{row}:{order}",
        detection=detection,
        prediction=ProductPrediction(
            bbox=bbox,
            product_id=product_id,
            confidence=0.8,
            is_unknown=unknown,
        ),
        detected_row=row,
        detected_order=order,
    )


class ExpectedPlanogramNormalizationTest(unittest.TestCase):
    def test_backend_quantity_is_metadata_not_repeated_visual_slots(self):
        products = normalize_expected_products(
            {
                "products": [
                    {
                        "planogramProductId": "pp-a",
                        "productId": "A",
                        "expectedRow": 1,
                        "expectedOrder": 1,
                        "expectedQuantity": 10,
                    },
                    {
                        "planogramProductId": "pp-b",
                        "productId": "B",
                        "expectedRow": 1,
                        "expectedOrder": 2,
                        "expectedQuantity": 12,
                    },
                ]
            }
        )

        self.assertEqual(len(products), 2)
        self.assertEqual([item.product_id for item in products], ["A", "B"])
        self.assertEqual([item.expected_quantity for item in products], [10, 12])

    def test_invalid_or_unpositioned_backend_products_are_skipped(self):
        products = normalize_expected_products(
            {
                "products": [
                    {"productId": "A", "expectedRow": None, "expectedOrder": 1},
                    {"productId": "B", "expectedRow": 1, "expectedOrder": 0},
                    {"expectedRow": 1, "expectedOrder": 2},
                ]
            }
        )

        self.assertEqual(products, [])


class LayoutComparatorTest(unittest.TestCase):
    def setUp(self) -> None:
        self.comparator = LayoutComparator()

    def test_perfect_match(self):
        result = self.comparator.compare(
            [expected("A", 1, 1), expected("B", 1, 2), expected("C", 1, 3)],
            [analyzed("A", 1, 1), analyzed("B", 1, 2), analyzed("C", 1, 3)],
        )

        self.assertEqual([item.status for item in result], [ComplianceStatus.CORRECT] * 3)

    def test_missing_middle_item_does_not_shift_later_products(self):
        result = self.comparator.compare(
            [
                expected("A", 1, 1),
                expected("B", 1, 2),
                expected("C", 1, 3),
                expected("D", 1, 4),
            ],
            [analyzed("A", 1, 1), analyzed("C", 1, 2), analyzed("D", 1, 3)],
        )

        self.assertEqual(
            [(item.product_id, item.status) for item in result],
            [
                ("A", ComplianceStatus.CORRECT),
                ("B", ComplianceStatus.MISSING),
                ("C", ComplianceStatus.CORRECT),
                ("D", ComplianceStatus.CORRECT),
            ],
        )

    def test_unknown_is_not_matched_and_expected_slot_is_missing(self):
        result = self.comparator.compare(
            [expected("A", 1, 1), expected("B", 1, 2), expected("C", 1, 3)],
            [
                analyzed("A", 1, 1),
                analyzed(None, 1, 2, unknown=True),
                analyzed("C", 1, 3),
            ],
        )

        counts = Counter(item.status for item in result)
        self.assertEqual(counts[ComplianceStatus.CORRECT], 2)
        self.assertEqual(counts[ComplianceStatus.MISSING], 1)
        self.assertEqual(counts[ComplianceStatus.UNKNOWN], 1)
        unknown = next(item for item in result if item.status == ComplianceStatus.UNKNOWN)
        self.assertIsNone(unknown.product_id)
        self.assertEqual((unknown.detected_row, unknown.detected_order), (1, 2))

    def test_swapped_relative_order_marks_one_deterministic_item_misplaced(self):
        result = self.comparator.compare(
            [expected("A", 1, 1), expected("B", 1, 2), expected("C", 1, 3)],
            [analyzed("A", 1, 1), analyzed("C", 1, 2), analyzed("B", 1, 3)],
        )

        statuses = {item.product_id: item.status for item in result}
        self.assertEqual(statuses["A"], ComplianceStatus.CORRECT)
        self.assertEqual(statuses["C"], ComplianceStatus.CORRECT)
        self.assertEqual(statuses["B"], ComplianceStatus.MISPLACED)

    def test_wrong_row_products_are_recovered_as_misplaced(self):
        result = self.comparator.compare(
            [
                expected("A", 1, 1),
                expected("B", 1, 2),
                expected("C", 2, 1),
                expected("D", 2, 2),
            ],
            [
                analyzed("A", 1, 1),
                analyzed("C", 1, 2),
                analyzed("B", 2, 1),
                analyzed("D", 2, 2),
            ],
        )

        statuses = {item.product_id: item.status for item in result}
        self.assertEqual(statuses["A"], ComplianceStatus.CORRECT)
        self.assertEqual(statuses["D"], ComplianceStatus.CORRECT)
        self.assertEqual(statuses["B"], ComplianceStatus.MISPLACED)
        self.assertEqual(statuses["C"], ComplianceStatus.MISPLACED)

    def test_known_but_unexpected_product_is_misplaced_not_unknown(self):
        result = self.comparator.compare(
            [expected("A", 1, 1), expected("B", 1, 2)],
            [analyzed("A", 1, 1), analyzed("X", 1, 2), analyzed("B", 1, 3)],
        )

        unexpected = next(item for item in result if item.product_id == "X")
        self.assertEqual(unexpected.status, ComplianceStatus.MISPLACED)
        self.assertIsNone(unexpected.expected_row)

    def test_duplicate_expected_identity_leaves_exactly_one_missing(self):
        result = self.comparator.compare(
            [
                expected("A", 1, 1, "first"),
                expected("A", 1, 2, "second"),
                expected("B", 1, 3),
            ],
            [analyzed("A", 1, 1), analyzed("B", 1, 2)],
        )

        counts = Counter((item.product_id, item.status) for item in result)
        self.assertEqual(counts[("A", ComplianceStatus.CORRECT)], 1)
        self.assertEqual(counts[("A", ComplianceStatus.MISSING)], 1)
        self.assertEqual(counts[("B", ComplianceStatus.CORRECT)], 1)

    def test_empty_detected_marks_every_expected_item_missing(self):
        result = self.comparator.compare(
            [expected("A", 1, 1), expected("B", 1, 2), expected("C", 1, 3)],
            [],
        )

        self.assertEqual([item.status for item in result], [ComplianceStatus.MISSING] * 3)

    def test_empty_expected_classifies_known_as_misplaced_and_unknown_as_unknown(self):
        result = self.comparator.compare(
            [],
            [
                analyzed("A", 1, 1),
                analyzed("B", 1, 2),
                analyzed(None, 1, 3, unknown=True),
            ],
        )

        self.assertEqual(
            Counter(item.status for item in result),
            Counter({ComplianceStatus.MISPLACED: 2, ComplianceStatus.UNKNOWN: 1}),
        )

    def test_rows_are_matched_independently_when_one_row_is_missing_an_item(self):
        result = self.comparator.compare(
            [
                expected("A", 1, 1),
                expected("B", 1, 2),
                expected("C", 2, 1),
                expected("D", 2, 2),
            ],
            [analyzed("A", 1, 1), analyzed("C", 2, 1), analyzed("D", 2, 2)],
        )

        counts = Counter(item.status for item in result)
        self.assertEqual(counts[ComplianceStatus.CORRECT], 3)
        self.assertEqual(counts[ComplianceStatus.MISSING], 1)


class FakeRecognizer(ProductRecognizer):
    def predict(self, crops, detections, context=None):
        product_ids = context
        return [
            ProductPrediction(
                bbox=detection.bbox,
                product_id=product_id,
                confidence=0.9,
                is_unknown=False,
            )
            for detection, product_id in zip(detections, product_ids)
        ]


class ComparisonPipelineIntegrationTest(unittest.TestCase):
    def test_fake_pipeline_output_can_be_compared_without_yolo_or_dino(self):
        detector = MagicMock()
        detector.detect.return_value = [
            DetectedObject(
                bbox=BoundingBox(x=10, y=10, w=10, h=20),
                confidence=0.9,
                class_id=0,
                class_name="product",
            )
        ]
        pipeline = AnalysisPipeline(detector, FakeRecognizer(), SpatialAssigner(0.5))
        expected_products = [expected("A", 1, 1), expected("B", 1, 2)]

        objects = pipeline.run(
            np.zeros((100, 100, 3), dtype=np.uint8),
            ["A"],
            expected_products,
        )
        result = LayoutComparator().compare(expected_products, objects)

        self.assertEqual(
            [(item.product_id, item.status) for item in result],
            [("A", ComplianceStatus.CORRECT), ("B", ComplianceStatus.MISSING)],
        )

    def test_missing_callback_item_has_no_bbox(self):
        result = LayoutComparator().compare([expected("A", 1, 1)], [])

        payload = map_comparison_results(result, (100, 100, 3))[0]

        self.assertEqual(payload["status"], "MISSING")
        self.assertEqual(payload["expectedRow"], 1)
        self.assertIsNone(payload["detectionID"])
        self.assertIsNone(payload["bboxX"])


if __name__ == "__main__":
    unittest.main()
