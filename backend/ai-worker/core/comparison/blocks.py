"""Blocks operations for planogram comparison."""

from collections import Counter, defaultdict

from core.comparison.geometry import _bbox
from core.comparison.rules import _known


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


def _pair_row_blocks(expected, observed):
    """Anchor a longest matching sequence before pairing displaced occurrences.

    A-B-A observed as B-A must match the final A, rather than manufacture an
    inversion by greedily assigning the observed A to the first expected A.
    Unanchored occurrences are still paired so actual swaps remain MISPLACED.
    """
    lengths = [[0] * (len(observed) + 1) for _ in range(len(expected) + 1)]
    for i in range(len(expected) - 1, -1, -1):
        for j in range(len(observed) - 1, -1, -1):
            lengths[i][j] = (
                1 + lengths[i + 1][j + 1]
                if expected[i]["productId"] == observed[j]["productId"]
                else max(lengths[i + 1][j], lengths[i][j + 1])
            )
    pairs = []
    i = j = 0
    while i < len(expected) and j < len(observed):
        if expected[i]["productId"] == observed[j]["productId"]:
            pairs.append((expected[i], observed[j]))
            i += 1
            j += 1
        elif lengths[i + 1][j] >= lengths[i][j + 1]:
            i += 1
        else:
            j += 1
    used_expected = {e["expectedBlockId"] for e, _ in pairs}
    used_observed = {o["observedBlockId"] for _, o in pairs}
    remaining_observed = defaultdict(list)
    for block in observed:
        if block["observedBlockId"] not in used_observed:
            remaining_observed[block["productId"]].append(block)
    for block in expected:
        candidates = remaining_observed[block["productId"]]
        if block["expectedBlockId"] not in used_expected and candidates:
            pairs.append((block, candidates.pop(0)))
    return pairs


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
                and row_expected[end]["expectedOrder"] == row_expected[end - 1]["expectedOrder"] + 1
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
        same_row_pairs[row] = _pair_row_blocks(expected_row, observed_row)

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
