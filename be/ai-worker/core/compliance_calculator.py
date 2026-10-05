"""Planogram compliance summary calculated from comparison results only."""
from __future__ import annotations

import logging
from collections import Counter
from typing import Sequence

from domain.models import ComparisonItem, ComplianceStatus, ComplianceSummary

logger = logging.getLogger(__name__)


def compliance_grade(score: float) -> str:
    """Map a compliance percentage to a deterministic letter grade."""
    if score >= 90.0:
        return "A"
    if score >= 80.0:
        return "B"
    if score >= 70.0:
        return "C"
    if score >= 60.0:
        return "D"
    return "F"


class ComplianceCalculator:
    """Calculate base slot compliance without confidence or extra-item weights."""

    def calculate(
        self,
        comparison_items: Sequence[ComparisonItem],
    ) -> ComplianceSummary:
        counts = Counter(item.status for item in comparison_items)
        expected_items = [
            item
            for item in comparison_items
            if item.expected_row is not None and item.expected_order is not None
        ]
        total_expected = len(expected_items)
        total_detected = sum(
            1 for item in comparison_items if item.detection_id is not None
        )
        correct_count = counts[ComplianceStatus.CORRECT]
        correct_expected = sum(
            1
            for item in expected_items
            if item.status == ComplianceStatus.CORRECT
        )

        raw_score = (
            correct_expected / total_expected * 100.0
            if total_expected > 0
            else 0.0
        )
        score = round(raw_score, 2)
        summary = ComplianceSummary(
            total_expected=total_expected,
            total_detected=total_detected,
            correct_count=correct_count,
            missing_count=counts[ComplianceStatus.MISSING],
            misplaced_count=counts[ComplianceStatus.MISPLACED],
            unknown_count=counts[ComplianceStatus.UNKNOWN],
            compliance_score=score,
            grade=compliance_grade(score),
        )
        logger.info(
            "Compliance summary: expected=%d detected=%d correct=%d missing=%d "
            "misplaced=%d unknown=%d score=%.2f grade=%s",
            summary.total_expected,
            summary.total_detected,
            summary.correct_count,
            summary.missing_count,
            summary.misplaced_count,
            summary.unknown_count,
            summary.compliance_score,
            summary.grade,
        )
        return summary


def build_session_kpi_results(
    comparison_items: Sequence[ComparisonItem],
    summary: ComplianceSummary,
) -> list[dict]:
    """Map non-correct comparison items to the existing backend KPI contract."""
    descriptions = {
        ComplianceStatus.MISSING: "Expected product was not detected",
        ComplianceStatus.MISPLACED: "Known product is outside its expected layout position",
        ComplianceStatus.UNKNOWN: "Detected product could not be recognized",
    }
    violations = [
        {
            "issueType": item.status.value,
            "issueDescription": descriptions[item.status],
            "causedByObjectId": item.detection_id,
        }
        for item in comparison_items
        if item.status != ComplianceStatus.CORRECT
    ]
    return [
        {
            "kpiType": "PLANOGRAM_COMPLIANCE",
            "score": summary.compliance_score,
            "violationCount": len(violations),
            "violationDetail": violations,
        }
    ]
