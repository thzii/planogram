"""Tests for comparison-derived planogram compliance."""
from __future__ import annotations

import unittest
from unittest.mock import MagicMock

import numpy as np

from core.compliance_calculator import ComplianceCalculator, compliance_grade
from core.pipeline import AnalysisPipeline
from core.planogram_comparison import LayoutComparator
from core.spatial_assignment import SpatialAssigner
from domain.models import (
    BoundingBox,
    ComparisonItem,
    ComplianceStatus,
    DetectedObject,
    ExpectedProduct,
    ProductPrediction,
)
from recognizer.product_recognizer import ProductRecognizer
from worker import build_completed_payload


def item(
    status: ComplianceStatus,
    product_id: str | None,
    *,
    expected: bool = False,
    detected: bool = False,
    row: int = 1,
    order: int = 1,
    quantity: int | None = None,
) -> ComparisonItem:
    return ComparisonItem(
        status=status,
        product_id=product_id,
        detection_id=f"d:{row}:{order}:{product_id}" if detected else None,
        expected_slot_id=f"e:{row}:{order}:{product_id}" if expected else None,
        expected_row=row if expected else None,
        expected_order=order if expected else None,
        expected_quantity=quantity,
        detected_row=row if detected else None,
        detected_order=order if detected else None,
        bbox=BoundingBox(x=10, y=10, w=20, h=30) if detected else None,
        confidence=0.2 if detected else None,
    )


class ComplianceCalculatorTest(unittest.TestCase):
    def setUp(self) -> None:
        self.calculator = ComplianceCalculator()

    def test_perfect_compliance(self):
        summary = self.calculator.calculate(
            [
                item(
                    ComplianceStatus.CORRECT,
                    sku,
                    expected=True,
                    detected=True,
                    order=index,
                )
                for index, sku in enumerate(("A", "B", "C"), start=1)
            ]
        )

        self.assertEqual(summary.total_expected, 3)
        self.assertEqual(summary.total_detected, 3)
        self.assertEqual(summary.correct_count, 3)
        self.assertEqual(summary.compliance_score, 100.0)
        self.assertEqual(summary.grade, "A")

    def test_missing_slot_reduces_score_using_expected_denominator(self):
        comparison = [
            item(ComplianceStatus.CORRECT, "A", expected=True, detected=True, order=1),
            item(ComplianceStatus.MISSING, "B", expected=True, order=2),
            item(ComplianceStatus.CORRECT, "C", expected=True, detected=True, order=3),
            item(ComplianceStatus.CORRECT, "D", expected=True, detected=True, order=4),
        ]

        summary = self.calculator.calculate(comparison)

        self.assertEqual(summary.total_expected, 4)
        self.assertEqual(summary.total_detected, 3)
        self.assertEqual(summary.missing_count, 1)
        self.assertEqual(summary.compliance_score, 75.0)

    def test_expected_side_misplaced_slot_is_in_denominator(self):
        summary = self.calculator.calculate(
            [
                item(ComplianceStatus.CORRECT, "A", expected=True, detected=True, order=1),
                item(ComplianceStatus.MISPLACED, "B", expected=True, detected=True, order=2),
                item(ComplianceStatus.CORRECT, "C", expected=True, detected=True, order=3),
            ]
        )

        self.assertEqual(summary.total_expected, 3)
        self.assertEqual(summary.misplaced_count, 1)
        self.assertEqual(summary.compliance_score, 66.67)

    def test_unknown_is_counted_but_not_added_to_expected_denominator(self):
        summary = self.calculator.calculate(
            [
                item(ComplianceStatus.CORRECT, "A", expected=True, detected=True, order=1),
                item(ComplianceStatus.MISSING, "B", expected=True, order=2),
                item(ComplianceStatus.CORRECT, "C", expected=True, detected=True, order=3),
                item(ComplianceStatus.UNKNOWN, None, detected=True, order=2),
            ]
        )

        self.assertEqual(summary.total_expected, 3)
        self.assertEqual(summary.total_detected, 3)
        self.assertEqual(summary.unknown_count, 1)
        self.assertEqual(summary.compliance_score, 66.67)

    def test_known_extra_is_misplaced_without_changing_base_score(self):
        summary = self.calculator.calculate(
            [
                item(ComplianceStatus.CORRECT, "A", expected=True, detected=True, order=1),
                item(ComplianceStatus.MISPLACED, "X", detected=True, order=2),
                item(ComplianceStatus.CORRECT, "B", expected=True, detected=True, order=2),
            ]
        )

        self.assertEqual(summary.total_expected, 2)
        self.assertEqual(summary.total_detected, 3)
        self.assertEqual(summary.misplaced_count, 1)
        self.assertEqual(summary.compliance_score, 100.0)

    def test_empty_expected_is_zero_not_one_hundred(self):
        summary = self.calculator.calculate(
            [item(ComplianceStatus.UNKNOWN, None, detected=True)]
        )

        self.assertEqual(summary.total_expected, 0)
        self.assertEqual(summary.compliance_score, 0.0)
        self.assertEqual(summary.grade, "F")

    def test_empty_detected_with_expected_slots_is_zero(self):
        summary = self.calculator.calculate(
            [
                item(ComplianceStatus.MISSING, "A", expected=True, order=1),
                item(ComplianceStatus.MISSING, "B", expected=True, order=2),
            ]
        )

        self.assertEqual(summary.total_detected, 0)
        self.assertEqual(summary.missing_count, 2)
        self.assertEqual(summary.compliance_score, 0.0)

    def test_multi_row_and_quantity_do_not_change_slot_weight(self):
        summary = self.calculator.calculate(
            [
                item(
                    ComplianceStatus.CORRECT,
                    "A",
                    expected=True,
                    detected=True,
                    row=1,
                    quantity=100,
                ),
                item(
                    ComplianceStatus.MISSING,
                    "B",
                    expected=True,
                    row=2,
                    quantity=1,
                ),
            ]
        )

        self.assertEqual(summary.total_expected, 2)
        self.assertEqual(summary.compliance_score, 50.0)

    def test_grade_boundaries(self):
        self.assertEqual(compliance_grade(90.0), "A")
        self.assertEqual(compliance_grade(89.99), "B")
        self.assertEqual(compliance_grade(80.0), "B")
        self.assertEqual(compliance_grade(70.0), "C")
        self.assertEqual(compliance_grade(60.0), "D")
        self.assertEqual(compliance_grade(59.99), "F")


class FakeRecognizer(ProductRecognizer):
    def predict(self, crops, detections, context=None):
        return [
            ProductPrediction(
                bbox=detection.bbox,
                product_id="A",
                confidence=0.9,
                is_unknown=False,
            )
            for detection in detections
        ]


class CompliancePipelineIntegrationTest(unittest.TestCase):
    def test_pipeline_comparator_calculator_and_callback_payload(self):
        detector = MagicMock()
        detector.detect.return_value = [
            DetectedObject(
                bbox=BoundingBox(x=10, y=10, w=20, h=30),
                confidence=0.9,
                class_id=0,
                class_name="product",
            )
        ]
        pipeline = AnalysisPipeline(detector, FakeRecognizer(), SpatialAssigner(0.5))
        expected = [
            ExpectedProduct(slot_id="slot-a", product_id="A", expected_row=1, expected_order=1),
            ExpectedProduct(slot_id="slot-b", product_id="B", expected_row=1, expected_order=2),
        ]

        analyzed = pipeline.run(np.zeros((100, 100, 3), dtype=np.uint8), None, expected)
        comparison = LayoutComparator().compare(expected, analyzed)
        summary = ComplianceCalculator().calculate(comparison)
        payload = build_completed_payload(analyzed, comparison, summary, (100, 100, 3), 12)

        self.assertEqual(payload["totalComplianceScore"], 50.0)
        self.assertEqual(payload["complianceGrade"], "F")
        self.assertEqual(payload["totalExpected"], 2)
        self.assertEqual(payload["totalDetected"], 1)
        self.assertEqual(payload["correctCount"], 1)
        self.assertEqual(payload["missingCount"], 1)
        self.assertEqual(len(payload["comparisonResults"]), 2)
        self.assertEqual(payload["sessionKpiResults"][0]["kpiType"], "PLANOGRAM_COMPLIANCE")


if __name__ == "__main__":
    unittest.main()
