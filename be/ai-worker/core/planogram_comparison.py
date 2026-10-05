"""Expected-vs-detected semantic sequence comparison for planograms."""
from __future__ import annotations

import logging
from collections import Counter, defaultdict
from typing import Sequence

from domain.models import (
    AnalyzedObject,
    ComparisonItem,
    ComplianceStatus,
    ExpectedProduct,
)

logger = logging.getLogger(__name__)


def normalize_expected_products(planogram: dict) -> list[ExpectedProduct]:
    """Normalize positioned backend products without treating quantity as slots.

    The backend stores one unique product entry at one expected row/order while
    expectedQuantity is inventory metadata (sample data contains quantities such
    as 10 at consecutive orders 1, 2, ...). It is therefore preserved but not
    expanded into repeated visual slots.
    """
    normalized: list[ExpectedProduct] = []
    for source_index, product in enumerate(planogram.get("products") or []):
        product_id = product.get("productId")
        expected_row = product.get("expectedRow")
        expected_order = product.get("expectedOrder")
        if not product_id:
            logger.warning("Skipping expected planogram item with missing productId")
            continue
        if not isinstance(expected_row, int) or expected_row <= 0:
            logger.warning("Skipping expected product %s with invalid expectedRow", product_id)
            continue
        if not isinstance(expected_order, int) or expected_order <= 0:
            logger.warning("Skipping expected product %s with invalid expectedOrder", product_id)
            continue

        planogram_product_id = product.get("planogramProductId")
        slot_id = str(planogram_product_id or f"{expected_row}:{expected_order}:{source_index}")
        quantity = product.get("expectedQuantity")
        normalized.append(
            ExpectedProduct(
                slot_id=slot_id,
                product_id=str(product_id),
                expected_row=expected_row,
                expected_order=expected_order,
                expected_quantity=quantity if isinstance(quantity, int) and quantity >= 0 else None,
            )
        )

    return sorted(
        normalized,
        key=lambda item: (item.expected_row, item.expected_order, item.slot_id),
    )


def _lcs_pairs(
    expected: Sequence[ExpectedProduct],
    detected: Sequence[AnalyzedObject],
) -> list[tuple[int, int]]:
    """Return deterministic expected/detected index pairs for one row."""
    expected_ids = [item.product_id for item in expected]
    detected_ids = [item.prediction.product_id for item in detected]
    rows = len(expected_ids) + 1
    columns = len(detected_ids) + 1
    lengths = [[0] * columns for _ in range(rows)]

    for expected_index in range(len(expected_ids) - 1, -1, -1):
        for detected_index in range(len(detected_ids) - 1, -1, -1):
            if expected_ids[expected_index] == detected_ids[detected_index]:
                lengths[expected_index][detected_index] = (
                    1 + lengths[expected_index + 1][detected_index + 1]
                )
            else:
                lengths[expected_index][detected_index] = max(
                    lengths[expected_index + 1][detected_index],
                    lengths[expected_index][detected_index + 1],
                )

    pairs: list[tuple[int, int]] = []
    expected_index = 0
    detected_index = 0
    while expected_index < len(expected_ids) and detected_index < len(detected_ids):
        if expected_ids[expected_index] == detected_ids[detected_index]:
            pairs.append((expected_index, detected_index))
            expected_index += 1
            detected_index += 1
        elif (
            lengths[expected_index + 1][detected_index]
            >= lengths[expected_index][detected_index + 1]
        ):
            # On equal alternatives, skip the earlier expected entry. This
            # deterministic policy keeps later detected sequence identity stable.
            expected_index += 1
        else:
            detected_index += 1
    return pairs


def _detected_item(
    analyzed: AnalyzedObject,
    status: ComplianceStatus,
    expected: ExpectedProduct | None = None,
) -> ComparisonItem:
    return ComparisonItem(
        status=status,
        product_id=analyzed.prediction.product_id,
        detection_id=analyzed.detection_id,
        expected_slot_id=expected.slot_id if expected else None,
        expected_row=expected.expected_row if expected else None,
        expected_order=expected.expected_order if expected else None,
        expected_quantity=expected.expected_quantity if expected else None,
        detected_row=analyzed.detected_row,
        detected_order=analyzed.detected_order,
        bbox=analyzed.prediction.bbox,
        confidence=analyzed.prediction.confidence,
    )


def _missing_item(expected: ExpectedProduct) -> ComparisonItem:
    return ComparisonItem(
        status=ComplianceStatus.MISSING,
        product_id=expected.product_id,
        expected_slot_id=expected.slot_id,
        expected_row=expected.expected_row,
        expected_order=expected.expected_order,
        expected_quantity=expected.expected_quantity,
    )


class LayoutComparator:
    """Compare product identity sequences per row using LCS plus identity recovery."""

    def compare(
        self,
        expected_products: Sequence[ExpectedProduct],
        analyzed_objects: Sequence[AnalyzedObject],
    ) -> list[ComparisonItem]:
        expected_by_row: dict[int, list[tuple[int, ExpectedProduct]]] = defaultdict(list)
        for index, item in enumerate(expected_products):
            expected_by_row[item.expected_row].append((index, item))
        for row in expected_by_row.values():
            row.sort(key=lambda entry: (entry[1].expected_order, entry[0]))

        known_by_row: dict[int, list[tuple[int, AnalyzedObject]]] = defaultdict(list)
        unknown_results: list[ComparisonItem] = []
        for index, item in enumerate(analyzed_objects):
            if item.prediction.is_unknown or item.prediction.product_id is None:
                unknown_results.append(_detected_item(item, ComplianceStatus.UNKNOWN))
                continue
            row = item.detected_row or 0
            known_by_row[row].append((index, item))
        for row in known_by_row.values():
            row.sort(key=lambda entry: (entry[1].detected_order or 0, entry[0]))

        correct_results: list[ComparisonItem] = []
        matched_expected: set[int] = set()
        matched_detected: set[int] = set()
        for row_number in sorted(set(expected_by_row) | set(known_by_row)):
            expected_entries = expected_by_row.get(row_number, [])
            detected_entries = known_by_row.get(row_number, [])
            pairs = _lcs_pairs(
                [entry[1] for entry in expected_entries],
                [entry[1] for entry in detected_entries],
            )
            for expected_row_index, detected_row_index in pairs:
                expected_index, expected = expected_entries[expected_row_index]
                detected_index, analyzed = detected_entries[detected_row_index]
                matched_expected.add(expected_index)
                matched_detected.add(detected_index)
                correct_results.append(
                    _detected_item(analyzed, ComplianceStatus.CORRECT, expected)
                )

        remaining_expected: dict[str, list[tuple[int, ExpectedProduct]]] = defaultdict(list)
        for index, expected in enumerate(expected_products):
            if index not in matched_expected:
                remaining_expected[expected.product_id].append((index, expected))

        misplaced_results: list[ComparisonItem] = []
        unmatched_known = [
            (index, item)
            for index, item in enumerate(analyzed_objects)
            if index not in matched_detected
            and not item.prediction.is_unknown
            and item.prediction.product_id is not None
        ]
        unmatched_known.sort(
            key=lambda entry: (
                entry[1].detected_row or 0,
                entry[1].detected_order or 0,
                entry[0],
            )
        )
        for _detected_index, analyzed in unmatched_known:
            product_id = analyzed.prediction.product_id
            candidates = remaining_expected.get(product_id or "")
            expected = None
            if candidates:
                candidate_position = min(
                    range(len(candidates)),
                    key=lambda position: (
                        candidates[position][1].expected_row != analyzed.detected_row,
                        abs(
                            candidates[position][1].expected_row
                            - (analyzed.detected_row or 0)
                        ),
                        abs(
                            candidates[position][1].expected_order
                            - (analyzed.detected_order or 0)
                        ),
                        candidates[position][0],
                    ),
                )
                _expected_index, expected = candidates.pop(candidate_position)
            misplaced_results.append(
                _detected_item(analyzed, ComplianceStatus.MISPLACED, expected)
            )

        missing_results: list[ComparisonItem] = []
        for candidates in remaining_expected.values():
            missing_results.extend(_missing_item(expected) for _index, expected in candidates)

        results = [
            *correct_results,
            *misplaced_results,
            *unknown_results,
            *missing_results,
        ]
        status_order = {
            ComplianceStatus.CORRECT: 0,
            ComplianceStatus.MISSING: 1,
            ComplianceStatus.MISPLACED: 2,
            ComplianceStatus.UNKNOWN: 3,
        }
        results.sort(
            key=lambda item: (
                item.expected_row if item.expected_row is not None else item.detected_row or 10**9,
                item.expected_order
                if item.expected_order is not None
                else item.detected_order or 10**9,
                status_order[item.status],
                item.detected_row or 10**9,
                item.detected_order or 10**9,
                item.product_id or "",
                item.expected_slot_id or "",
                item.detection_id or "",
            )
        )

        counts = Counter(item.status.value for item in results)
        logger.info(
            "Planogram comparison: expected=%d detected=%d correct=%d missing=%d "
            "misplaced=%d unknown=%d",
            len(expected_products),
            len(analyzed_objects),
            counts[ComplianceStatus.CORRECT.value],
            counts[ComplianceStatus.MISSING.value],
            counts[ComplianceStatus.MISPLACED.value],
            counts[ComplianceStatus.UNKNOWN.value],
        )
        return results
