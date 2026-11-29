"""Assemble deterministic planogram compliance from comparison operations."""

from collections import defaultdict

from core.comparison.blocks import (
    _expected_blocks,
    _match_blocks,
    _observed_blocks,
    _set_expected,
    _set_observed,
)
from core.comparison.geometry import _infer_geometry
from core.comparison.geometry import observe_geometry as observe_geometry
from core.comparison.quantity import _quantity_metrics
from core.comparison.rules import _known
from core.comparison.shelves import confirmed_groups

COMPARATOR_VERSION = "3.0.0"


def compare_planogram(planogram, detections, candidate_ids=None):
    products = planogram.get("products") or []
    expected, validation_errors = _expected_blocks(products)
    _, groups, geometry_uncertain = _infer_geometry(detections)
    if planogram.get("shelfGeometry") is not None:
        groups, geometry_uncertain = confirmed_groups(detections, planogram["shelfGeometry"])
    layout = planogram.get("layout") or {}
    configured_rows = layout.get("rows")
    if configured_rows is None:
        configured_rows = max(
            (block["expectedRow"] for block in expected if type(block["expectedRow"]) is int),
            default=0,
        )
    if type(configured_rows) is not int or configured_rows < 1:
        validation_errors.append("Planogram layout row count is missing or invalid")
    elif any(
        type(block["expectedRow"]) is int and block["expectedRow"] > configured_rows
        for block in expected
    ):
        validation_errors.append("ExpectedRow exceeds the Planogram layout row count")

    limitations = list(validation_errors)
    if any(block["expectedPosition"] not in (None, "") for block in expected):
        limitations.append(
            "ExpectedPosition is preserved as descriptive metadata but is not a placement axis"
        )
    if planogram.get("kpiRules") or planogram.get("targetMetrics"):
        limitations.append(
            "Configured custom KPI rules/targets are not evaluated by the block comparator"
        )
    if planogram.get("competitorProducts"):
        limitations.append(
            "Competitor assignments are not evaluated by the organization Product recognizer"
        )
    if geometry_uncertain:
        limitations.append(
            "At least one detection crosses a shelf boundary or fits multiple shelf groups"
        )
    row_mapping_available = (
        not validation_errors
        and not geometry_uncertain
        and (not groups or len(groups) == configured_rows)
    )
    if groups and len(groups) != configured_rows:
        limitations.append(
            f"Visible shelf groups ({len(groups)}) do not match Planogram rows ({configured_rows}); row placement is unavailable"
        )
    if not groups:
        limitations.append("No visible objects were available for shelf inference")

    observed, object_to_block = _observed_blocks(groups, row_mapping_available)
    expected_ids = {block["productId"] for block in expected if block["productId"]}
    missing_candidates = expected_ids - set(candidate_ids) if candidate_ids is not None else set()
    if missing_candidates:
        limitations.append(
            "Compatible READY embeddings are unavailable for: "
            + ", ".join(sorted(missing_candidates))
        )

    if validation_errors:
        for block in expected:
            _set_expected(block, "UNAVAILABLE", "Expected placement metadata is invalid")
        for block in observed:
            if block["productId"] is not None:
                _set_observed(block, "UNAVAILABLE", "Expected placement metadata is invalid")
        matched = []
    else:
        matched = _match_blocks(expected, observed, row_mapping_available, missing_candidates)

    evaluatable = [block for block in expected if block["evaluable"]]
    correct = sum(block["status"] == "CORRECT" for block in expected)
    missing = sum(block["status"] == "MISSING" for block in expected)
    misplaced = sum(block["status"] == "MISPLACED" for block in expected)
    ambiguous = sum(block["status"] == "AMBIGUOUS" for block in expected)
    unevaluable = sum(block["status"] == "UNAVAILABLE" for block in expected)
    extra = sum(block["status"] == "EXTRA" for block in observed)
    unknown = sum(1 for detection in detections if not _known(detection.get("productID")))
    block_score = 100 * correct / len(evaluatable) if evaluatable else None
    if not expected:
        limitations.append("No expected blocks; block compliance is unavailable")
    block_status = (
        "AVAILABLE"
        if expected and len(evaluatable) == len(expected)
        else "PARTIAL"
        if evaluatable
        else "UNAVAILABLE"
    )

    quantity = _quantity_metrics(products, detections, missing_candidates)
    # expectedQuantity means visible front facings, never stock hidden behind them.
    # Never publish a full-shelf score from a partially assessable subset.
    facings_known = all(
        type(block["expectedQuantity"]) is int and block["expectedQuantity"] >= 0
        for block in expected
    )
    expected_facings = (
        sum(block["expectedQuantity"] for block in expected) if facings_known else None
    )
    observed_by_id = {block["observedBlockId"]: block for block in observed}
    correct_facings = (
        sum(
            min(
                block["expectedQuantity"],
                observed_by_id[block["matchedObservedBlockId"]]["actualQuantity"],
            )
            for block in expected
            if block["status"] == "CORRECT"
        )
        if facings_known
        else None
    )
    planogram_score = (
        100 * correct_facings / expected_facings
        if block_status == "AVAILABLE" and expected_facings
        else None
    )
    evaluation_coverage = 100 * len(evaluatable) / len(expected) if expected else None
    presence_score = (
        100 * len(expected_ids & {d.get("productID") for d in detections}) / len(expected_ids)
        if expected_ids and not missing_candidates
        else None
    )
    if not facings_known or not expected_facings:
        limitations.append("Positive total expected facings are required for Planogram compliance")
    if block_status == "PARTIAL":
        limitations.append(
            "Planogram compliance is withheld until all expected blocks are evaluable"
        )
    observed_by_product = defaultdict(list)
    for block in observed:
        if block["productId"] is not None:
            observed_by_product[block["productId"]].append(block)
    expected_by_product = defaultdict(list)
    for block in expected:
        expected_by_product[block["productId"]].append(block)
    for product in quantity["products"]:
        pid = product["productId"]
        product["observedRows"] = sorted(
            {
                block["observedRow"]
                for block in observed_by_product[pid]
                if block["observedRow"] is not None
            }
        )
        product["observedOrders"] = [
            block["observedOrder"]
            for block in sorted(
                observed_by_product[pid],
                key=lambda block: (block["inferredGroupIndex"], block["observedOrder"]),
            )
        ]
        placement_statuses = {block["status"] for block in expected_by_product[pid]}
        product["placementStatus"] = (
            next(iter(placement_statuses))
            if len(placement_statuses) == 1
            else "MIXED"
            if placement_statuses
            else "EXTRA"
        )

    detection_results = {}
    for detection in detections:
        observed_block = object_to_block[detection["objectID"]]
        detection_results[detection["objectID"]] = {
            "detectedRowIndex": observed_block["observedRow"],
            "detectedOrderIndex": observed_block["observedOrder"]
            if observed_block["productId"] is not None
            else None,
            "complianceStatus": observed_block["status"],
        }

    evaluation_limitations = list(dict.fromkeys(limitations))
    result = {
        "modelVersion": "planogram-compliance-v3",
        "comparatorVersion": COMPARATOR_VERSION,
        "scoreScope": "FACING_PLACEMENT",
        "planogramComplianceScore": planogram_score,
        "planogramComplianceStatus": "AVAILABLE" if planogram_score is not None else "UNAVAILABLE",
        "expectedFacings": expected_facings,
        "correctFacings": correct_facings,
        "evaluationCoverage": evaluation_coverage,
        "presenceScore": presence_score,
        "blockComplianceStatus": block_status,
        "blockComplianceScore": block_score,
        "totalExpectedBlocks": len(expected),
        "totalObservedBlocks": len(observed),
        "totalEvaluatableExpectedBlocks": len(evaluatable),
        "correctBlocks": correct,
        "missingBlocks": missing,
        "misplacedBlocks": misplaced,
        "extraBlocks": extra,
        "unknownObjects": unknown,
        "ambiguousBlocks": ambiguous,
        "unevaluableBlocks": unevaluable,
        **{key: value for key, value in quantity.items() if key != "products"},
        "unknownCount": unknown,
        "misplacedCount": misplaced,
        "rowInferenceMethod": "BBOX_VERTICAL_AFFINITY_TOP_TO_BOTTOM",
        "orderInferenceMethod": "CONSECUTIVE_PRODUCT_RUN_CENTER_X",
        "limitations": evaluation_limitations,
        "evaluationLimitations": evaluation_limitations,
        "products": quantity["products"],
        "expectedBlocks": expected,
        "observedBlocks": observed,
        "matchedBlocks": matched,
    }
    recognition_score = (
        100 * sum(_known(d.get("productID")) for d in detections) / len(detections)
        if detections
        else None
    )
    kpis = [
        {
            "kpiType": "PLANOGRAM_COMPLIANCE",
            "score": planogram_score,
            "violationCount": expected_facings - correct_facings
            if planogram_score is not None
            else None,
            "violationDetail": [],
        },
        {
            "kpiType": "BLOCK_COMPLIANCE",
            "score": block_score,
            "violationCount": missing + misplaced,
            "violationDetail": [
                {
                    "issueType": block["status"],
                    "issueDescription": block["reason"] or block["status"],
                    "causedByObjectId": None,
                }
                for block in expected
                if block["status"] in ("MISSING", "MISPLACED")
            ],
        },
        {
            "kpiType": "QUANTITY_COVERAGE",
            "score": quantity["quantityScore"],
            "violationCount": quantity["missingUnits"],
            "violationDetail": [],
        },
        {"kpiType": "EXTRA_BLOCKS", "score": None, "violationCount": extra, "violationDetail": []},
        {
            "kpiType": "UNKNOWN_OBJECTS",
            "score": None,
            "violationCount": unknown,
            "violationDetail": [
                {
                    "issueType": "UNKNOWN",
                    "issueDescription": "No Product match above the recognition threshold",
                    "causedByObjectId": detection["objectID"],
                }
                for detection in detections
                if not _known(detection.get("productID"))
            ],
        },
        {
            "kpiType": "AMBIGUOUS_BLOCKS",
            "score": None,
            "violationCount": ambiguous + unevaluable,
            "violationDetail": [],
        },
    ]
    return result, detection_results, planogram_score, recognition_score, kpis
