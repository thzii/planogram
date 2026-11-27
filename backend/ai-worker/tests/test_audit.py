"""Business verdicts and evidence handling without models or infrastructure."""

import unittest
from copy import deepcopy

from core.audit import DEFAULT_POLICY, audit_planogram
from tests.test_compliance import block, detection


class AuditTest(unittest.TestCase):
    def run_audit(
        self,
        products=None,
        detections=None,
        confirmed=True,
        empty=False,
        policy=None,
        candidates=None,
    ):
        planogram = {
            "products": products if products is not None else [block("a", 1, 1, 4)],
            "layout": {
                "rows": max((b["expectedRow"] for b in products), default=1) if products else 1
            },
            "compliancePolicy": deepcopy(policy or DEFAULT_POLICY),
            "captureEvidence": {
                "fullShelfConfirmed": confirmed,
                "emptyShelfConfirmed": empty,
                "source": "INSPECTOR_CONFIRMATION",
                "confirmedBy": "inspector-1",
                "confirmedAt": "2026-11-27T00:00:00Z",
            },
        }
        return audit_planogram(planogram, detections or [], candidates)

    def objects(self, pid="a", count=4):
        return [detection(f"{pid}-{i}", pid, i * 12, 0) for i in range(count)]

    def rule(self, result, kind):
        return [r for r in result["ruleResults"] if r["ruleType"] == kind]

    def test_exact_match_passes_with_confirmed_scope(self):
        result, _, score, _, _ = self.run_audit(detections=self.objects())
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "PASS")
        self.assertFalse(result["reviewRequired"])
        self.assertEqual(result["evaluationCoverage"], 100)
        self.assertEqual(result["metricResults"]["adjacency"]["status"], "NOT_APPLICABLE")

    def test_shortage_reduces_score_and_fails(self):
        result, _, score, _, _ = self.run_audit(detections=self.objects(count=1))
        self.assertEqual(score, 25)
        self.assertEqual(result["decision"], "FAIL")

    def test_surplus_has_full_score_but_fails_exact_policy(self):
        result, _, score, _, _ = self.run_audit(detections=self.objects(count=6))
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "FAIL")
        self.assertEqual(self.rule(result, "FACING_COUNT")[0]["observedValue"], 6)

    def test_minimum_policy_permits_surplus_in_the_correct_block(self):
        result, _, score, _, _ = self.run_audit(
            detections=self.objects(count=6), policy={**DEFAULT_POLICY, "facingMode": "MINIMUM"}
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "PASS")

    def test_unconfirmed_scope_never_passes_or_invents_shortages(self):
        result, objects, score, _, _ = self.run_audit(
            detections=self.objects(count=1), confirmed=False
        )
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")
        self.assertEqual(result["missingBlocks"], 0)
        self.assertIsNone(result["missingUnits"])
        self.assertIsNone(result["products"][0]["missingQuantity"])
        self.assertEqual(objects["a-0"]["complianceStatus"], "UNAVAILABLE")

    def test_no_detections_does_not_prove_empty_shelf(self):
        result, _, score, _, _ = self.run_audit()
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")
        self.assertEqual(result["missingBlocks"], 0)

    def test_confirmed_empty_shelf_scores_zero_and_fails(self):
        result, _, score, _, _ = self.run_audit(empty=True)
        self.assertEqual(score, 0)
        self.assertEqual(result["decision"], "FAIL")
        self.assertEqual(result["missingBlocks"], 1)

    def test_conflicting_empty_confirmation_requires_review(self):
        result, _, score, _, _ = self.run_audit(detections=self.objects(), empty=True)
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")

    def test_unknown_does_not_become_a_missing_or_unauthorized_violation(self):
        result, _, score, _, _ = self.run_audit(detections=self.objects("UNKNOWN", 1))
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")
        self.assertEqual(result["missingBlocks"], 0)
        self.assertEqual(result["unauthorizedFacings"], 0)
        self.assertFalse(any(r["status"] == "FAIL" for r in result["ruleResults"]))

    def test_missing_reference_is_review_instead_of_stockout(self):
        result, _, score, _, _ = self.run_audit(empty=True, candidates=[])
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")
        self.assertEqual(result["missingBlocks"], 0)

    def test_unauthorized_products_fail_even_at_full_score(self):
        result, _, score, _, _ = self.run_audit(
            detections=self.objects() + [detection("x", "x", 60, 0)]
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "FAIL")
        self.assertEqual(result["unauthorizedFacings"], 1)

    def test_permitted_extra_does_not_add_score_or_cause_failure(self):
        result, _, score, _, _ = self.run_audit(
            detections=self.objects() + [detection("x", "x", 60, 0)],
            policy={**DEFAULT_POLICY, "allowedProductIds": ["x"]},
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "PASS")

    def test_known_failure_survives_other_unknown_evidence(self):
        result, _, score, _, _ = self.run_audit(
            detections=self.objects()
            + [detection("x", "x", 60, 0), detection("u", "UNKNOWN", 80, 0)]
        )
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "FAIL")
        self.assertTrue(result["reviewRequired"])

    def test_adjacency_is_distinct_from_order_and_allowlist(self):
        result, _, score, _, _ = self.run_audit(
            products=[block("a", 1, 1), block("b", 1, 2)],
            detections=[
                detection("a", "a", 0, 0),
                detection("x", "x", 20, 0),
                detection("b", "b", 40, 0),
            ],
            policy={
                **DEFAULT_POLICY,
                "allowedProductIds": ["x"],
                "adjacencyRules": [{"row": 1, "leftOrder": 1, "rightOrder": 2}],
            },
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["decision"], "FAIL")
        self.assertEqual(self.rule(result, "ADJACENCY")[0]["status"], "FAIL")

    def test_ambiguous_single_repeated_sku_is_not_greedily_scored(self):
        result, _, score, _, _ = self.run_audit(
            products=[block("a", 1, 1), block("b", 1, 2), block("a", 1, 3)],
            detections=[detection("a", "a", 0, 0)],
        )
        self.assertIsNone(score)
        self.assertEqual(result["ambiguousBlocks"], 2)
        self.assertTrue(result["reviewRequired"])

    def test_repeated_sku_sequence_anchor_retains_a_determinate_shortage(self):
        result, _, score, _, _ = self.run_audit(
            products=[block("a", 1, 1), block("b", 1, 2), block("a", 1, 3)],
            detections=[detection("b", "b", 0, 0), detection("a", "a", 20, 0)],
        )
        self.assertAlmostEqual(score, 200 / 3)
        self.assertEqual(result["decision"], "FAIL")
        self.assertFalse(result["reviewRequired"])

    def test_unsupported_policy_never_passes(self):
        result, _, score, _, _ = self.run_audit(
            detections=self.objects(), policy={**DEFAULT_POLICY, "inventedRule": True}
        )
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")

    def test_zero_facings_is_invalid_configuration(self):
        result, _, score, _, _ = self.run_audit(
            products=[block("a", 1, 1, 0)], detections=self.objects()
        )
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")

    def test_unconfirmed_extra_never_proves_the_wrong_shelf_failed(self):
        result, _, score, _, _ = self.run_audit(
            detections=[detection("x", "x", 0, 0)], confirmed=False
        )
        self.assertIsNone(score)
        self.assertEqual(result["decision"], "REVIEW_REQUIRED")


if __name__ == "__main__":
    unittest.main()
