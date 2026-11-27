"""Quantity operations for planogram comparison."""

from collections import Counter, defaultdict

from core.comparison.rules import _known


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
