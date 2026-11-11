"""Deterministic block-level Planogram comparison.

The comparator owns shelf geometry inference and compliance semantics. It does
not alter detection or recognition. Expected rows/orders are 1-based. Visible
rows are mapped top-to-bottom only when the number of geometric groups agrees
with the Planogram row count; otherwise placement is reported as unavailable.
"""

from collections import Counter, defaultdict
from statistics import median

UNKNOWN_PRODUCTS = (None, "", "UNKNOWN")
COMPARATOR_VERSION = "2.0.0"


def _known(product_id):
    return product_id not in UNKNOWN_PRODUCTS


def _bbox(detection):
    box = detection.get("bbox") or {}
    values = tuple(box.get(field) for field in ("x", "y", "w", "h"))
    if any(type(value) not in (int, float) for value in values) or values[2] <= 0 or values[3] <= 0:
        raise ValueError(f"Invalid bbox for {detection.get('objectID')}")
    return values


def _vertical_affinity(left, right):
    _, ly, _, lh = _bbox(left)
    _, ry, _, rh = _bbox(right)
    overlap = max(0.0, min(ly + lh, ry + rh) - max(ly, ry))
    overlap_ratio = overlap / min(lh, rh)
    center_distance = abs((ly + lh / 2) - (ry + rh / 2))
    center_score = 1.0 - center_distance / max(lh, rh)
    return max(overlap_ratio, center_score)


def _infer_geometry(detections):
    """Cluster visible objects into rows without using expected SKU placement."""
    object_ids = [d.get("objectID") for d in detections]
    if any(not object_id for object_id in object_ids) or len(set(object_ids)) != len(object_ids):
        raise ValueError("Detection objectID values must be present and unique")
    for detection in detections:
        _bbox(detection)

    ordered = sorted(
        detections,
        key=lambda d: (
            _bbox(d)[1] + _bbox(d)[3] / 2,
            _bbox(d)[0] + _bbox(d)[2] / 2,
            d["objectID"],
        ),
    )
    groups = []
    uncertain = False
    for detection in ordered:
        candidates = []
        for index, group in enumerate(groups):
            affinity = median(_vertical_affinity(detection, member) for member in group)
            if affinity >= 0.35:
                candidates.append((affinity, index))
        if not candidates:
            groups.append([detection])
            continue
        candidates.sort(reverse=True)
        if len(candidates) > 1 and candidates[0][0] - candidates[1][0] < 0.15:
            uncertain = True
        groups[candidates[0][1]].append(detection)

    groups.sort(key=lambda group: median(_bbox(item)[1] + _bbox(item)[3] / 2 for item in group))
    observations = {}
    for group_index, group in enumerate(groups, 1):
        left_to_right = sorted(
            group,
            key=lambda d: (
                _bbox(d)[0] + _bbox(d)[2] / 2,
                _bbox(d)[1] + _bbox(d)[3] / 2,
                d["objectID"],
            ),
        )
        recognized_order = 0
        for detection in left_to_right:
            if _known(detection.get("productID")):
                recognized_order += 1
                order = recognized_order
            else:
                order = None
            observations[detection["objectID"]] = (group_index, order)
        group[:] = left_to_right
    return observations, groups, uncertain


def observe_geometry(detections):
    """Backward-compatible geometry view used by existing callers/tests."""
    observations, _, _ = _infer_geometry(detections)
    return observations


def _expected_blocks(products):
    blocks = []
    errors = []
    seen_ids = set()
    positions = set()
    for index, product in enumerate(products):
        block_id = product.get("planogramProductId") or f"expected-{index + 1}"
        if block_id in seen_ids:
            errors.append(f"Duplicate PlanogramProductID: {block_id}")
            block_id = f"{block_id}-{index + 1}"
        seen_ids.add(block_id)
        pid = product.get("productId")
        row = product.get("expectedRow")
        order = product.get("expectedOrder")
        quantity = product.get("expectedQuantity")
        if not pid:
            errors.append(f"Expected block {block_id} has no ProductID")
        if type(row) is not int or row < 1:
            errors.append(f"Expected block {block_id} has invalid ExpectedRow")
        if type(order) is not int or order < 1:
            errors.append(f"Expected block {block_id} has invalid ExpectedOrder")
        if quantity is not None and (type(quantity) is not int or quantity < 0):
            errors.append(f"Expected block {block_id} has invalid ExpectedQuantity")
        if type(row) is int and row >= 1 and type(order) is int and order >= 1:
            if (row, order) in positions:
                errors.append(f"Duplicate expected position row {row}, order {order}")
            positions.add((row, order))
        blocks.append(
            {
                "expectedBlockId": block_id,
                "planogramProductId": product.get("planogramProductId"),
                "productId": pid,
                "productName": product.get("productName"),
                "expectedRow": row,
                "expectedOrder": order,
                "expectedQuantity": quantity,
                "expectedPosition": product.get("expectedPosition"),
                "status": "PENDING",
                "matchedObservedBlockId": None,
                "reason": None,
                "evaluable": False,
            }
        )
    by_row = defaultdict(list)
    for block in blocks:
        if type(block["expectedRow"]) is int and type(block["expectedOrder"]) is int:
            by_row[block["expectedRow"]].append(block["expectedOrder"])
    for row, orders in by_row.items():
        if sorted(orders) != list(range(1, len(orders) + 1)):
            errors.append(f"ExpectedOrder values for row {row} must be contiguous from 1")
    return blocks, errors


def _observed_blocks(groups, row_mapping_available):
    blocks = []
    object_to_block = {}
    for group_index, group in enumerate(groups, 1):
        current = None
        order = 0
        for detection in group:
            pid = detection.get("productID") if _known(detection.get("productID")) else None
            if current is None or current["productId"] != pid:
                order += 1
                current = {
                    "observedBlockId": f"observed-{group_index}-{order}",
                    "productId": pid,
                    "observedRow": group_index if row_mapping_available else None,
                    "inferredGroupIndex": group_index,
                    "observedOrder": order,
                    "actualQuantity": 0,
                    "objectIds": [],
                    "boundingBoxes": [],
                    "status": "UNKNOWN" if pid is None else "PENDING",
                    "matchedExpectedBlockId": None,
                    "reason": "Recognition did not produce a ProductID" if pid is None else None,
                }
                blocks.append(current)
            x, y, w, h = _bbox(detection)
            current["actualQuantity"] += 1
            current["objectIds"].append(detection["objectID"])
            current["boundingBoxes"].append({"x": x, "y": y, "w": w, "h": h})
            object_to_block[detection["objectID"]] = current
    return blocks, object_to_block


def _quantity_metrics(products, detections, missing_candidates):
    recognized = [d for d in detections if _known(d.get("productID"))]
    actual = Counter(d["productID"] for d in recognized)
    expected_groups = defaultdict(list)
    for product in products:
        if product.get("productId"):
            expected_groups[product["productId"]].append(product)
    expected_quantities = {}
    quantities_known = True
    for pid, entries in expected_groups.items():
        values = [entry.get("expectedQuantity") for entry in entries]
        if any(type(value) is not int or value < 0 for value in values):
            expected_quantities[pid] = None
            quantities_known = False
        else:
            expected_quantities[pid] = sum(values)
    expected_units = sum(expected_quantities.values()) if quantities_known else None
    assessable = not missing_candidates
    matched_units = (
        sum(min(actual[pid], quantity) for pid, quantity in expected_quantities.items())
        if quantities_known and assessable
        else None
    )
    missing_units = expected_units - matched_units if matched_units is not None else None
    extra_units = sum(count for pid, count in actual.items() if pid not in expected_groups)
    extra_units += sum(
        max(0, actual[pid] - quantity)
        for pid, quantity in expected_quantities.items()
        if quantity is not None
    )
    quantity_score = (
        100 * matched_units / expected_units
        if matched_units is not None and expected_units
        else None
    )
    product_results = []
    for pid in sorted(set(expected_groups) | set(actual)):
        entries = expected_groups.get(pid, [])
        quantity = expected_quantities.get(pid)
        actual_quantity = actual[pid]
        available = pid not in missing_candidates
        missing = max(0, quantity - actual_quantity) if quantity is not None and available else None
        extra = (
            actual_quantity
            if not entries
            else max(0, actual_quantity - quantity)
            if quantity is not None
            else None
        )
        if not available:
            status = "UNAVAILABLE"
        elif not entries:
            status = "EXTRA"
        elif quantity is None:
            status = "PRESENT" if actual_quantity else "MISSING"
        elif actual_quantity == quantity:
            status = "QUANTITY_MATCH"
        elif actual_quantity < quantity:
            status = "MISSING" if actual_quantity == 0 else "SHORTAGE"
        else:
            status = "EXCESS"
        product_results.append(
            {
                "productId": pid,
                "productName": next(
                    (entry.get("productName") for entry in entries if entry.get("productName")),
                    None,
                ),
                "expectedQuantity": quantity,
                "actualQuantity": actual_quantity,
                "expectedRow": entries[0].get("expectedRow") if len(entries) == 1 else None,
                "expectedOrder": entries[0].get("expectedOrder") if len(entries) == 1 else None,
                "expectedPosition": entries[0].get("expectedPosition")
                if len(entries) == 1
                else None,
                "observedRows": [],
                "observedOrders": [],
                "missingQuantity": missing,
                "extraQuantity": extra,
                "status": status,
                "placementStatus": "PENDING",
            }
        )
    return {
        "quantityScore": quantity_score,
        "expectedUnits": expected_units,
        "matchedUnits": matched_units,
        "missingUnits": missing_units,
        "extraUnits": extra_units,
        "missingProductCount": (
            sum(result["status"] == "MISSING" for result in product_results) if assessable else None
        ),
        "products": product_results,
    }


def _set_expected(block, status, reason=None, observed=None):
    block["status"] = status
    block["reason"] = reason
    block["evaluable"] = status in ("CORRECT", "MISSING", "MISPLACED")
    if observed is not None:
        block["matchedObservedBlockId"] = observed["observedBlockId"]


def _set_observed(block, status, reason=None, expected=None):
    block["status"] = status
    block["reason"] = reason
    if expected is not None:
        block["matchedExpectedBlockId"] = expected["expectedBlockId"]


def _match_blocks(expected, observed, row_mapping_available, missing_candidates):
    matched = []
    remaining_expected = list(expected)
    remaining_observed = [block for block in observed if block["productId"] is not None]

    for block in list(remaining_expected):
        if block["productId"] in missing_candidates:
            _set_expected(
                block, "UNAVAILABLE", "No compatible READY embedding exists for this Product"
            )
            remaining_expected.remove(block)

    if not row_mapping_available:
        observed_products = Counter(block["productId"] for block in remaining_observed)
        expected_products = {block["productId"] for block in remaining_expected}
        for block in list(remaining_expected):
            if observed_products[block["productId"]] == 0:
                _set_expected(block, "MISSING", "No observed block has this ProductID")
            else:
                _set_expected(
                    block, "UNAVAILABLE", "Visible shelf groups cannot be mapped to Planogram rows"
                )
            remaining_expected.remove(block)
        for block in remaining_observed:
            if block["productId"] not in expected_products:
                _set_observed(block, "EXTRA", "Product is not present in the Planogram")
            else:
                _set_observed(
                    block, "UNAVAILABLE", "Visible shelf groups cannot be mapped to Planogram rows"
                )
        return matched

    # Adjacent repeated SKU blocks cannot be separated without a visible boundary.
    by_row = defaultdict(list)
    for block in remaining_expected:
        by_row[block["expectedRow"]].append(block)
    ambiguous_expected = set()
    ambiguous_observed = set()
    for row, row_expected in by_row.items():
        row_expected.sort(key=lambda block: block["expectedOrder"])
        start = 0
        while start < len(row_expected):
            end = start + 1
            while (
                end < len(row_expected)
                and row_expected[end]["productId"] == row_expected[start]["productId"]
            ):
                end += 1
            run = row_expected[start:end]
            if len(run) > 1:
                candidates = [
                    block
                    for block in remaining_observed
                    if block["observedRow"] == row and block["productId"] == run[0]["productId"]
                ]
                if 0 < len(candidates) < len(run):
                    for block in run:
                        ambiguous_expected.add(block["expectedBlockId"])
                        _set_expected(
                            block,
                            "AMBIGUOUS",
                            "Adjacent repeated SKU blocks have no observable boundary",
                        )
                    for block in candidates:
                        ambiguous_observed.add(block["observedBlockId"])
                        _set_observed(
                            block,
                            "AMBIGUOUS",
                            "One observed SKU run may represent multiple expected blocks",
                        )
            start = end
    remaining_expected = [
        block for block in remaining_expected if block["expectedBlockId"] not in ambiguous_expected
    ]
    remaining_observed = [
        block for block in remaining_observed if block["observedBlockId"] not in ambiguous_observed
    ]

    # Match same-row occurrences by ProductID. Inversions, rather than absolute
    # indices, identify reorder so a missing/extra block does not cascade errors.
    same_row_pairs = defaultdict(list)
    for row in sorted({block["expectedRow"] for block in remaining_expected}):
        expected_row = sorted(
            (block for block in remaining_expected if block["expectedRow"] == row),
            key=lambda block: block["expectedOrder"],
        )
        observed_row = sorted(
            (block for block in remaining_observed if block["observedRow"] == row),
            key=lambda block: block["observedOrder"],
        )
        expected_by_product = defaultdict(list)
        observed_by_product = defaultdict(list)
        for block in expected_row:
            expected_by_product[block["productId"]].append(block)
        for block in observed_row:
            observed_by_product[block["productId"]].append(block)
        for pid in set(expected_by_product) & set(observed_by_product):
            for expected_block, observed_block in zip(
                expected_by_product[pid], observed_by_product[pid]
            ):
                same_row_pairs[row].append((expected_block, observed_block))

    paired_expected = {e["expectedBlockId"] for pairs in same_row_pairs.values() for e, _ in pairs}
    paired_observed = {o["observedBlockId"] for pairs in same_row_pairs.values() for _, o in pairs}
    for pairs in same_row_pairs.values():
        misplaced = set()
        for index, (expected_left, observed_left) in enumerate(pairs):
            for expected_right, observed_right in pairs[index + 1 :]:
                expected_delta = expected_left["expectedOrder"] - expected_right["expectedOrder"]
                observed_delta = observed_left["observedOrder"] - observed_right["observedOrder"]
                if expected_delta * observed_delta < 0:
                    misplaced.update(
                        (expected_left["expectedBlockId"], expected_right["expectedBlockId"])
                    )
        for expected_block, observed_block in pairs:
            status = "MISPLACED" if expected_block["expectedBlockId"] in misplaced else "CORRECT"
            reason = (
                "Observed block order conflicts with ExpectedOrder"
                if status == "MISPLACED"
                else None
            )
            _set_expected(expected_block, status, reason, observed_block)
            _set_observed(observed_block, status, reason, expected_block)
            matched.append(
                {
                    "expectedBlockId": expected_block["expectedBlockId"],
                    "observedBlockId": observed_block["observedBlockId"],
                    "productId": expected_block["productId"],
                    "expectedRow": expected_block["expectedRow"],
                    "expectedOrder": expected_block["expectedOrder"],
                    "observedRow": observed_block["observedRow"],
                    "observedOrder": observed_block["observedOrder"],
                    "status": status,
                    "reason": reason,
                }
            )

    remaining_expected = [
        block for block in remaining_expected if block["expectedBlockId"] not in paired_expected
    ]
    remaining_observed = [
        block for block in remaining_observed if block["observedBlockId"] not in paired_observed
    ]

    expected_by_product = defaultdict(list)
    observed_by_product = defaultdict(list)
    for block in remaining_expected:
        expected_by_product[block["productId"]].append(block)
    for block in remaining_observed:
        observed_by_product[block["productId"]].append(block)
    cross_expected = set()
    cross_observed = set()
    for pid in set(expected_by_product) & set(observed_by_product):
        for expected_block, observed_block in zip(
            expected_by_product[pid], observed_by_product[pid]
        ):
            reason = "Observed block is on a different shelf row"
            _set_expected(expected_block, "MISPLACED", reason, observed_block)
            _set_observed(observed_block, "MISPLACED", reason, expected_block)
            cross_expected.add(expected_block["expectedBlockId"])
            cross_observed.add(observed_block["observedBlockId"])
            matched.append(
                {
                    "expectedBlockId": expected_block["expectedBlockId"],
                    "observedBlockId": observed_block["observedBlockId"],
                    "productId": pid,
                    "expectedRow": expected_block["expectedRow"],
                    "expectedOrder": expected_block["expectedOrder"],
                    "observedRow": observed_block["observedRow"],
                    "observedOrder": observed_block["observedOrder"],
                    "status": "MISPLACED",
                    "reason": reason,
                }
            )
    remaining_expected = [
        block for block in remaining_expected if block["expectedBlockId"] not in cross_expected
    ]
    remaining_observed = [
        block for block in remaining_observed if block["observedBlockId"] not in cross_observed
    ]

    for block in remaining_expected:
        _set_expected(block, "MISSING", "No observed block matches this expected ProductID")
    expected_products = {block["productId"] for block in expected}
    for block in remaining_observed:
        reason = (
            "Product is not present in the Planogram"
            if block["productId"] not in expected_products
            else "Observed block exceeds the expected occurrences"
        )
        _set_observed(block, "EXTRA", reason)
    return matched


def compare_planogram(planogram, detections, candidate_ids=None):
    products = planogram.get("products") or []
    expected, validation_errors = _expected_blocks(products)
    _, groups, geometry_uncertain = _infer_geometry(detections)
    layout = planogram.get("layout") or {}
    configured_rows = layout.get("rows")
    if configured_rows is None:
        configured_rows = max(
            (block["expectedRow"] for block in expected if type(block["expectedRow"]) is int),
            default=0,
        )
    if type(configured_rows) is not int or configured_rows < 1:
        validation_errors.append("Planogram layout row count is missing or invalid")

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
        limitations.append("At least one detection fits multiple vertical shelf groups")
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
        "modelVersion": "block-compliance-v2",
        "comparatorVersion": COMPARATOR_VERSION,
        "scoreScope": "BLOCK_PLACEMENT",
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
    return result, detection_results, block_score, recognition_score, kpis
