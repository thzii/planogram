"""Evidence-aware retail audit. Legacy comparators keep their original semantics."""

from collections import Counter
from copy import deepcopy

from core.compliance import compare_planogram

MODEL_VERSION = "planogram-audit-v4"
DEFAULT_POLICY = {
    "policyVersion": "relative-v1",
    "facingMode": "EXACT",
    "allowedProductIds": [],
    "adjacencyRules": [],
}


def _policy(planogram):
    supplied = planogram.get("compliancePolicy") or {}
    policy = {**deepcopy(DEFAULT_POLICY), **supplied}
    errors = []
    if set(supplied) - set(DEFAULT_POLICY):
        errors.append("Unsupported compliance policy fields")
    if policy["policyVersion"] != "relative-v1" or policy["facingMode"] not in ("EXACT", "MINIMUM"):
        errors.append("Unsupported compliance policy version or facing mode")
    allowed = policy["allowedProductIds"]
    if not isinstance(allowed, list) or any(not isinstance(p, str) or not p for p in allowed):
        errors.append("Allowed products must be ProductIDs")
        policy["allowedProductIds"] = []
    positions = {
        (p.get("expectedRow"), p.get("expectedOrder")) for p in planogram.get("products", [])
    }
    rules = policy["adjacencyRules"]
    if not isinstance(rules, list):
        errors.append("Adjacency rules must be a list")
        rules = []
    for rule in rules:
        if not isinstance(rule, dict) or set(rule) != {"row", "leftOrder", "rightOrder"}:
            errors.append("Unsupported adjacency rule")
            continue
        row, left, right = (rule[k] for k in ("row", "leftOrder", "rightOrder"))
        if (
            any(type(v) is not int for v in (row, left, right))
            or right != left + 1
            or (row, left) not in positions
            or (row, right) not in positions
        ):
            errors.append("Adjacency must reference consecutive expected blocks on one row")
    policy["adjacencyRules"] = rules
    return policy, errors


def _ambiguous_occurrences(expected, observed):
    """Find repeated occurrences with multiple optimal sequence assignments."""
    ambiguous = set()
    for row in {b["expectedRow"] for b in expected}:
        es = sorted(
            (b for b in expected if b["expectedRow"] == row), key=lambda b: b["expectedOrder"]
        )
        os = sorted(
            (b for b in observed if b["observedRow"] == row and b["productId"]),
            key=lambda b: b["observedOrder"],
        )
        n, m = len(es), len(os)
        prefix = [[0] * (m + 1) for _ in range(n + 1)]
        suffix = [[0] * (m + 1) for _ in range(n + 1)]
        for i in range(n):
            for j in range(m):
                prefix[i + 1][j + 1] = (
                    prefix[i][j] + 1
                    if es[i]["productId"] == os[j]["productId"]
                    else max(prefix[i][j + 1], prefix[i + 1][j])
                )
        for i in range(n - 1, -1, -1):
            for j in range(m - 1, -1, -1):
                suffix[i][j] = (
                    suffix[i + 1][j + 1] + 1
                    if es[i]["productId"] == os[j]["productId"]
                    else max(suffix[i + 1][j], suffix[i][j + 1])
                )
        ec, oc = Counter(b["productId"] for b in es), Counter(b["productId"] for b in os)
        for j, ob in enumerate(os):
            choices = [
                e
                for i, e in enumerate(es)
                if e["productId"] == ob["productId"]
                and prefix[i][j] + 1 + suffix[i + 1][j + 1] == suffix[0][0]
            ]
            if len(choices) > 1 and ec[ob["productId"]] != oc[ob["productId"]]:
                ambiguous.update(e["expectedBlockId"] for e in choices)
    return ambiguous


def audit_planogram(planogram, detections, candidate_ids=None):
    result, placements, _, recognition, _ = compare_planogram(planogram, detections, candidate_ids)
    policy, errors = _policy(planogram)
    if any(
        b.get("reason") == "Expected placement metadata is invalid"
        for b in result["expectedBlocks"]
    ):
        errors.append("Expected placement metadata is invalid")
    if planogram.get("kpiRules") or planogram.get("targetMetrics"):
        errors.append(
            "Custom KPI rules must be converted to supported compliance policy rules before audit"
        )
    evidence = planogram.get("captureEvidence") or {}
    confirmed = (
        evidence.get("fullShelfConfirmed") is True
        and evidence.get("source") == "INSPECTOR_CONFIRMATION"
        and bool(evidence.get("confirmedBy"))
        and bool(evidence.get("confirmedAt"))
    )
    empty_confirmed = evidence.get("emptyShelfConfirmed") is True
    evidence_conflict = empty_confirmed and bool(detections)
    usable = confirmed and not evidence_conflict and (bool(detections) or empty_confirmed)
    expected, observed = result["expectedBlocks"], result["observedBlocks"]
    observed_by_id = {b["observedBlockId"]: b for b in observed}
    unknown = result["unknownObjects"]
    missing_candidates = (
        {b["productId"] for b in expected} - set(candidate_ids)
        if candidate_ids is not None
        else set()
    )
    if not expected or any(
        type(b["expectedQuantity"]) is not int or b["expectedQuantity"] <= 0 for b in expected
    ):
        errors.append("Every required block needs a positive expected facing count")
    ambiguous = _ambiguous_occurrences(expected, observed)
    for block in expected:
        status = block["status"]
        if block["expectedBlockId"] in ambiguous:
            block["status"] = "AMBIGUOUS"
            block["reason"] = "Repeated SKU occurrences have multiple valid sequence assignments"
        elif not usable or (unknown and status in ("MISSING", "MISPLACED")):
            block["status"] = "UNAVAILABLE"
            block["reason"] = (
                "Shelf scope or recognition evidence is insufficient to verify this placement"
            )
        block["evaluable"] = block["status"] in ("CORRECT", "MISSING", "MISPLACED")
        if block.get("matchedObservedBlockId"):
            ob = observed_by_id[block["matchedObservedBlockId"]]
            ob["status"], ob["reason"] = block["status"], block["reason"]
    if not usable:
        for ob in observed:
            if ob["productId"]:
                ob["status"] = "UNAVAILABLE"
    findings = []

    def check(
        rule_id, kind, status, reason, expected_value=None, actual=None, block=None, objects=None
    ):
        findings.append(
            {
                "ruleId": rule_id,
                "ruleType": kind,
                "status": status,
                "required": True,
                "severity": "MAJOR",
                "reason": reason,
                "expectedValue": expected_value,
                "observedValue": actual,
                "expectedBlockId": block["expectedBlockId"] if block else None,
                "objectIds": objects or [],
            }
        )

    check(
        "configuration",
        "CONFIGURATION",
        "UNKNOWN" if errors else "PASS",
        "; ".join(errors) if errors else "Supported policy and facing requirements",
    )
    check(
        "capture",
        "CAPTURE_SCOPE",
        "PASS" if usable else "UNKNOWN",
        "Inspector confirmed a complete readable image of the intended shelf"
        if usable
        else "Confirm full shelf coverage and readable, unobstructed products; recapture if needed",
    )
    expected_pids = {b["productId"] for b in expected}
    actual_counts = Counter(d.get("productID") for d in detections)
    for pid in sorted(expected_pids):
        present = actual_counts[pid] > 0
        status = (
            "UNKNOWN"
            if not usable or pid in missing_candidates
            else "PASS"
            if present
            else "UNKNOWN"
            if unknown
            else "FAIL"
        )
        check(
            f"presence:{pid}",
            "SKU_PRESENCE",
            status,
            "Required SKU is present"
            if status == "PASS"
            else "Verify or replenish the required SKU",
            1,
            int(present),
            objects=[d["objectID"] for d in detections if d.get("productID") == pid],
        )
    for block in expected:
        ob = observed_by_id.get(block.get("matchedObservedBlockId"))
        objects = ob["objectIds"] if ob else []
        placement_status = (
            "PASS"
            if block["status"] == "CORRECT"
            else "FAIL"
            if block["status"] in ("MISSING", "MISPLACED")
            else "UNKNOWN"
        )
        check(
            f"placement:{block['expectedBlockId']}",
            "BLOCK_PLACEMENT",
            placement_status,
            block["reason"] or "Correct SKU, row and relative order",
            block=block,
            objects=objects,
        )
        qty = ob["actualQuantity"] if ob else 0
        target = block["expectedQuantity"]
        if (
            not usable
            or errors
            or block["status"] in ("AMBIGUOUS", "UNAVAILABLE")
            or (unknown and qty < target)
        ):
            facing_status = "UNKNOWN"
        else:
            facing_status = (
                "PASS"
                if (qty >= target if policy["facingMode"] == "MINIMUM" else qty == target)
                else "FAIL"
            )
        check(
            f"facing:{block['expectedBlockId']}",
            "FACING_COUNT",
            facing_status,
            "Facing count meets policy"
            if facing_status == "PASS"
            else "Verify and correct the block facing count",
            target,
            qty if usable else None,
            block,
            objects,
        )
    allowed = set(policy["allowedProductIds"])
    unauthorized = [
        b for b in observed if b["productId"] and b["productId"] not in expected_pids | allowed
    ]
    unauthorized_count = sum(b["actualQuantity"] for b in unauthorized)
    for ob in observed:
        if usable and ob["productId"] in allowed and ob["productId"] not in expected_pids:
            ob["status"] = "PERMITTED"
    extra_occurrences = [
        b for b in observed if b["productId"] in expected_pids and b["status"] == "EXTRA"
    ]
    extra_count = sum(b["actualQuantity"] for b in extra_occurrences)
    check(
        "unauthorized",
        "UNAUTHORIZED_PRODUCTS",
        "UNKNOWN"
        if not usable
        else "FAIL"
        if unauthorized_count
        else "UNKNOWN"
        if unknown
        else "PASS",
        "Remove products outside the planogram and permitted exceptions"
        if unauthorized_count
        else "Check for unauthorized products",
        0,
        unauthorized_count,
        objects=[oid for b in unauthorized for oid in b["objectIds"]],
    )
    check(
        "extra-occurrences",
        "EXTRA_BLOCKS",
        "UNKNOWN" if not usable else "FAIL" if extra_count else "UNKNOWN" if unknown else "PASS",
        "Remove or relocate excess SKU blocks" if extra_count else "No excess SKU blocks verified",
        0,
        extra_count,
        objects=[oid for b in extra_occurrences for oid in b["objectIds"]],
    )
    check(
        "recognition",
        "RECOGNITION",
        "UNKNOWN" if unknown or missing_candidates else "PASS",
        "Review unknown products or supply missing recognition references"
        if unknown or missing_candidates
        else "Recognition references and detected SKUs are available",
        0,
        unknown,
        objects=[d["objectID"] for d in detections if d.get("productID") in (None, "", "UNKNOWN")],
    )
    by_position = {(b["expectedRow"], b["expectedOrder"]): b for b in expected}
    for index, rule in enumerate(policy["adjacencyRules"]):
        if errors:
            break
        left = by_position[(rule["row"], rule["leftOrder"])]
        right = by_position[(rule["row"], rule["rightOrder"])]
        lo, ro = (observed_by_id.get(b.get("matchedObservedBlockId")) for b in (left, right))
        status = "UNKNOWN"
        if usable and left["evaluable"] and right["evaluable"]:
            if lo and ro:
                between = [
                    b
                    for b in observed
                    if b["observedRow"] == lo["observedRow"]
                    and min(lo["observedOrder"], ro["observedOrder"])
                    < b["observedOrder"]
                    < max(lo["observedOrder"], ro["observedOrder"])
                ]
                if not any(b["productId"] is None for b in between):
                    status = (
                        "PASS"
                        if lo["observedRow"] == ro["observedRow"]
                        and ro["observedOrder"] == lo["observedOrder"] + 1
                        else "FAIL"
                    )
            elif not unknown:
                status = "FAIL"
        check(
            f"adjacency:{index}",
            "ADJACENCY",
            status,
            "Required blocks must be consecutive in the specified direction",
            block=left,
            objects=(lo["objectIds"] if lo else []) + (ro["objectIds"] if ro else []),
        )
    if errors or evidence_conflict:
        for finding in findings:
            finding["status"] = "UNKNOWN"
    evaluable = [b for b in expected if b["evaluable"]]
    counts = Counter(b["status"] for b in expected)
    valid_facings = bool(expected) and all(
        type(b["expectedQuantity"]) is int and b["expectedQuantity"] > 0 for b in expected
    )
    expected_facings = sum(b["expectedQuantity"] for b in expected) if valid_facings else None
    correct_facings = (
        sum(
            min(
                b["expectedQuantity"], observed_by_id[b["matchedObservedBlockId"]]["actualQuantity"]
            )
            for b in expected
            if b["status"] == "CORRECT"
        )
        if valid_facings
        else None
    )
    complete = (
        usable and not errors and not unknown and len(evaluable) == len(expected) and valid_facings
    )
    score = 100 * correct_facings / expected_facings if complete else None
    for b in result["matchedBlocks"]:
        eb = next(e for e in expected if e["expectedBlockId"] == b["expectedBlockId"])
        b["status"], b["reason"] = eb["status"], eb["reason"]
    for ob in observed:
        for oid in ob["objectIds"]:
            placements[oid]["complianceStatus"] = ob["status"]
    rule_counts = Counter(f["status"] for f in findings)
    review_required = rule_counts["UNKNOWN"] > 0
    decision = "FAIL" if rule_counts["FAIL"] else "REVIEW_REQUIRED" if review_required else "PASS"
    metrics = {}
    for name, kind in (
        ("presence", "SKU_PRESENCE"),
        ("placement", "BLOCK_PLACEMENT"),
        ("facingAccuracy", "FACING_COUNT"),
        ("adjacency", "ADJACENCY"),
    ):
        checks = [f for f in findings if f["ruleType"] == kind]
        evaluated = sum(f["status"] in ("PASS", "FAIL") for f in checks)
        passed = sum(f["status"] == "PASS" for f in checks)
        metrics[name] = {
            "status": "NOT_APPLICABLE"
            if not checks
            else "AVAILABLE"
            if evaluated == len(checks)
            else "PARTIAL"
            if evaluated
            else "UNAVAILABLE",
            "score": 100 * passed / len(checks) if checks and evaluated == len(checks) else None,
            "passed": passed,
            "evaluated": evaluated,
            "total": len(checks),
        }
    # Quantities from an incomplete image are observations, not verified shortages.
    if not usable or unknown or missing_candidates:
        for key in ("quantityScore", "matchedUnits", "missingUnits", "missingProductCount"):
            result[key] = None
        for product in result["products"]:
            product["missingQuantity"] = None
            if product["status"] in ("MISSING", "SHORTAGE", "QUANTITY_MATCH"):
                product["status"] = "UNAVAILABLE"
    for product in result["products"]:
        statuses = {b["status"] for b in expected if b["productId"] == product["productId"]}
        product["placementStatus"] = (
            next(iter(statuses)) if len(statuses) == 1 else "MIXED" if statuses else "EXTRA"
        )
    limitations = list(result["evaluationLimitations"]) + errors
    if not usable:
        limitations.append(
            "Full shelf scope and image readability require inspector confirmation; no full-shelf score is published"
        )
    if evidence_conflict:
        limitations.append(
            "Empty shelf confirmation conflicts with detected objects; review the image"
        )
    if unknown:
        limitations.append("Unknown facings prevent a complete shelf score")
    if ambiguous:
        limitations.append("Repeated SKU matching is ambiguous; review the affected blocks")
    result.update(
        {
            "modelVersion": MODEL_VERSION,
            "comparatorVersion": "4.0.0",
            "compliancePolicy": policy,
            "captureEvidence": evidence,
            "captureCoverage": "VERIFIED" if usable else "UNVERIFIED",
            "decision": decision,
            "reviewRequired": review_required,
            "ruleResults": findings,
            "metricResults": metrics,
            "planogramComplianceScore": score,
            "planogramComplianceStatus": "AVAILABLE" if score is not None else "UNAVAILABLE",
            "expectedFacings": expected_facings,
            "correctFacings": correct_facings if usable else None,
            "evaluationCoverage": 100 * (len(findings) - rule_counts["UNKNOWN"]) / len(findings),
            "blockEvaluationCoverage": 100 * len(evaluable) / len(expected) if expected else None,
            "blockComplianceScore": metrics["placement"]["score"],
            "blockComplianceStatus": metrics["placement"]["status"],
            "presenceScore": metrics["presence"]["score"],
            "totalEvaluatableExpectedBlocks": len(evaluable),
            "correctBlocks": counts["CORRECT"],
            "missingBlocks": counts["MISSING"],
            "misplacedBlocks": counts["MISPLACED"],
            "ambiguousBlocks": counts["AMBIGUOUS"],
            "unevaluableBlocks": counts["UNAVAILABLE"],
            "extraBlocks": sum(ob["status"] == "EXTRA" for ob in observed),
            "unauthorizedFacings": unauthorized_count,
            "extraBlockFacings": extra_count,
            "limitations": list(dict.fromkeys(limitations)),
            "evaluationLimitations": list(dict.fromkeys(limitations)),
        }
    )
    kpis = [
        {
            "kpiType": "PLANOGRAM_COMPLIANCE",
            "score": score,
            "violationCount": rule_counts["FAIL"],
            "violationDetail": [
                {
                    "issueType": f["ruleType"],
                    "issueDescription": f["reason"],
                    "causedByObjectId": oid,
                }
                for f in findings
                if f["status"] == "FAIL"
                for oid in (f["objectIds"] or [None])
            ],
        }
    ]
    return result, placements, score, recognition, kpis
