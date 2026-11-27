"""Synthetic block-comparator tests; no model or infrastructure is loaded."""

import itertools
import unittest

from core.compliance import compare_planogram, observe_geometry


def block(pid, row, order, quantity=1, block_id=None, **fields):
    return {
        "planogramProductId": block_id or f"{pid}-{row}-{order}",
        "productId": pid,
        "productName": pid.upper(),
        "expectedQuantity": quantity,
        "expectedRow": row,
        "expectedOrder": order,
        **fields,
    }


def detection(oid, pid, x, y, w=10, h=10):
    return {"objectID": oid, "productID": pid, "bbox": {"x": x, "y": y, "w": w, "h": h}}


class BlockComplianceTest(unittest.TestCase):
    def compare(self, products, detections, rows=None, candidate_ids=None):
        planogram = {
            "products": products,
            "layout": {
                "rows": rows or max((item.get("expectedRow") or 1 for item in products), default=1)
            },
        }
        return compare_planogram(planogram, detections, candidate_ids)

    def test_exact_layout_match(self):
        result, objects, score, recognition, _ = self.compare(
            [block("a", 1, 1, 2), block("b", 1, 2), block("c", 2, 1)],
            [
                detection("a1", "a", 0, 0),
                detection("a2", "a", 12, 1),
                detection("b1", "b", 30, 0),
                detection("c1", "c", 0, 40),
            ],
            rows=2,
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["correctBlocks"], 3)
        self.assertEqual(result["totalObservedBlocks"], 3)
        self.assertEqual(result["quantityScore"], 100)
        self.assertEqual(recognition, 100)
        self.assertEqual(objects["a1"]["complianceStatus"], "CORRECT")

    def test_wrong_sku_is_missing_plus_extra_without_cascade(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2)],
            [detection("a", "a", 0, 0), detection("x", "x", 20, 0)],
        )
        self.assertEqual(
            (result["correctBlocks"], result["missingBlocks"], result["extraBlocks"]), (1, 1, 1)
        )
        self.assertEqual(score, 50)

    def test_wrong_row(self):
        result, objects, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 2, 1)],
            [detection("b", "b", 0, 0), detection("a", "a", 0, 40)],
            rows=2,
        )
        self.assertEqual(result["misplacedBlocks"], 2)
        self.assertEqual(score, 0)
        self.assertEqual(objects["a"]["complianceStatus"], "MISPLACED")

    def test_reordered_blocks_marks_both_inversion_participants(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2), block("c", 1, 3)],
            [detection("b", "b", 0, 0), detection("a", "a", 20, 0), detection("c", "c", 40, 0)],
        )
        self.assertEqual(result["misplacedBlocks"], 2)
        self.assertEqual(result["correctBlocks"], 1)
        self.assertAlmostEqual(score, 100 / 3)

    def test_missing_block_does_not_shift_following_order(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2), block("c", 1, 3)],
            [detection("a", "a", 0, 0), detection("c", "c", 20, 0)],
        )
        self.assertEqual(
            (result["correctBlocks"], result["missingBlocks"], result["misplacedBlocks"]), (2, 1, 0)
        )
        self.assertAlmostEqual(score, 200 / 3)

    def test_extra_block_does_not_shift_following_order(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2)],
            [detection("a", "a", 0, 0), detection("x", "x", 20, 0), detection("b", "b", 40, 0)],
        )
        self.assertEqual((result["correctBlocks"], result["extraBlocks"]), (2, 1))
        self.assertEqual(score, 100)

    def test_repeated_sku_across_rows(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1, block_id="a-top"), block("a", 2, 1, block_id="a-bottom")],
            [detection("a1", "a", 0, 0), detection("a2", "a", 0, 40)],
            rows=2,
        )
        self.assertEqual(result["correctBlocks"], 2)
        self.assertEqual(score, 100)

    def test_repeated_sku_on_same_row_when_separated(self):
        result, _, score, _, _ = self.compare(
            [
                block("a", 1, 1, block_id="a-left"),
                block("b", 1, 2),
                block("a", 1, 3, block_id="a-right"),
            ],
            [detection("a1", "a", 0, 0), detection("b", "b", 20, 0), detection("a2", "a", 40, 0)],
        )
        self.assertEqual(result["correctBlocks"], 3)
        self.assertEqual(score, 100)

    def test_adjacent_repeated_sku_is_ambiguous_not_fabricated(self):
        result, objects, score, _, _ = self.compare(
            [block("a", 1, 1, block_id="a1"), block("a", 1, 2, block_id="a2")],
            [detection("one", "a", 0, 0), detection("two", "a", 12, 0)],
        )
        self.assertEqual(result["ambiguousBlocks"], 2)
        self.assertEqual(result["totalObservedBlocks"], 1)
        self.assertIsNone(score)
        self.assertEqual(objects["one"]["complianceStatus"], "AMBIGUOUS")

    def test_quantity_difference_does_not_change_placement(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1, quantity=4)], [detection("a", "a", 0, 0)]
        )
        self.assertEqual(score, 25)
        self.assertEqual(result["blockComplianceScore"], 100)
        self.assertEqual(result["correctBlocks"], 1)
        self.assertEqual(result["quantityScore"], 25)

    def test_unknown_detection_is_not_assigned_a_sku(self):
        result, objects, score, recognition, _ = self.compare(
            [block("a", 1, 1)], [detection("a", "a", 0, 0), detection("u", "UNKNOWN", 20, 0)]
        )
        self.assertEqual(score, 100)
        self.assertEqual(result["unknownObjects"], 1)
        self.assertEqual(objects["u"]["complianceStatus"], "UNKNOWN")
        self.assertEqual(recognition, 50)

    def test_empty_shelf_is_unavailable_when_visible_groups_cannot_map_rows(self):
        result, objects, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 3, 1)],
            [detection("a", "a", 0, 0), detection("b", "b", 0, 50)],
            rows=3,
        )
        self.assertIsNone(score)
        self.assertEqual(result["unevaluableBlocks"], 2)
        self.assertIsNone(objects["a"]["detectedRowIndex"])

    def test_empty_detection_marks_expected_blocks_missing(self):
        result, _, score, recognition, _ = self.compare([block("a", 1, 1)], [])
        self.assertEqual(result["missingBlocks"], 1)
        self.assertEqual(score, 0)
        self.assertIsNone(recognition)

    def test_product_outside_planogram_remains_extra_with_real_id(self):
        result, _, _, _, _ = self.compare([block("a", 1, 1)], [detection("x", "outside", 0, 0)])
        extra = next(item for item in result["observedBlocks"] if item["status"] == "EXTRA")
        self.assertEqual(extra["productId"], "outside")

    def test_invalid_or_missing_placement_metadata_is_unavailable(self):
        malformed = {
            "planogramProductId": "bad",
            "productId": "a",
            "expectedQuantity": 1,
            "expectedRow": None,
            "expectedOrder": 1,
        }
        result, objects, score, _, _ = self.compare([malformed], [detection("a", "a", 0, 0)])
        self.assertIsNone(score)
        self.assertEqual(result["blockComplianceStatus"], "UNAVAILABLE")
        self.assertEqual(objects["a"]["complianceStatus"], "UNAVAILABLE")

    def test_no_usable_recognition_embedding_is_not_a_missing_violation(self):
        result, _, score, _, _ = self.compare([block("a", 1, 1)], [], candidate_ids=[])
        self.assertIsNone(score)
        self.assertEqual(result["expectedBlocks"][0]["status"], "UNAVAILABLE")
        self.assertEqual(result["missingBlocks"], 0)

    def test_snapshot_contract_contains_expected_observed_and_matches(self):
        result, _, _, _, _ = self.compare([block("a", 1, 1)], [detection("a", "a", 0, 0)])
        self.assertEqual(result["modelVersion"], "planogram-compliance-v3")
        self.assertEqual(result["comparatorVersion"], "3.0.0")
        self.assertEqual(len(result["expectedBlocks"]), 1)
        self.assertEqual(len(result["observedBlocks"]), 1)
        self.assertEqual(len(result["matchedBlocks"]), 1)
        self.assertEqual(result["matchedBlocks"][0]["status"], "CORRECT")

    def test_quantity_presence_regression_aggregates_repeated_blocks(self):
        result, _, _, _, _ = self.compare(
            [block("a", 1, 1, 2, "a1"), block("b", 1, 2, 1), block("a", 1, 3, 3, "a2")],
            [detection("a1", "a", 0, 0), detection("b", "b", 20, 0), detection("a2", "a", 40, 0)],
        )
        product_a = next(item for item in result["products"] if item["productId"] == "a")
        self.assertEqual(product_a["expectedQuantity"], 5)
        self.assertEqual(product_a["actualQuantity"], 2)
        self.assertEqual(product_a["missingQuantity"], 3)
        self.assertEqual(result["expectedUnits"], 6)

    def test_geometry_is_deterministic_and_uses_center_x(self):
        detections = [
            detection("right", "b", 50, 1),
            detection("left", "a", 0, 0),
            detection("bottom", "c", 0, 40),
        ]
        baseline = observe_geometry(detections)
        for permutation in itertools.permutations(detections):
            self.assertEqual(observe_geometry(permutation), baseline)
        self.assertEqual(baseline["left"], (1, 1))
        self.assertEqual(baseline["right"], (1, 2))
        self.assertEqual(baseline["bottom"][0], 2)

    def test_facing_score_weights_by_expected_facings(self):
        result, _, score, _, kpis = self.compare(
            [block("a", 1, 1, 4), block("b", 1, 2, 3), block("c", 1, 3, 3)],
            [
                detection("a1", "a", 0, 0),
                detection("a2", "a", 12, 0),
                detection("b1", "b", 30, 0),
                detection("b2", "b", 42, 0),
                detection("b3", "b", 54, 0),
            ],
        )
        self.assertEqual(score, 50)
        self.assertEqual(result["expectedFacings"], 10)
        self.assertEqual(result["correctFacings"], 5)
        self.assertEqual(result["planogramComplianceStatus"], "AVAILABLE")
        self.assertEqual(result["evaluationCoverage"], 100)
        self.assertAlmostEqual(result["presenceScore"], 200 / 3)
        self.assertEqual(kpis[0]["score"], score)

    def test_misplaced_facings_do_not_contribute_to_total(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1, 2), block("b", 2, 1, 1)],
            [detection("b", "b", 0, 0), detection("a1", "a", 0, 40), detection("a2", "a", 12, 40)],
            rows=2,
        )
        self.assertEqual(result["quantityScore"], 100)
        self.assertEqual(result["presenceScore"], 100)
        self.assertEqual(result["correctFacings"], 0)
        self.assertEqual(score, 0)

    def test_excess_facings_cannot_compensate_for_another_sku_shortage(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2)],
            [detection("a1", "a", 0, 0), detection("a2", "a", 12, 0)],
        )
        self.assertEqual(score, 50)
        self.assertEqual(result["extraUnits"], 1)

    def test_partial_evaluation_does_not_publish_a_full_shelf_score(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2), block("c", 1, 3)],
            [detection("a", "a", 0, 0)],
            candidate_ids=["a"],
        )
        self.assertIsNone(score)
        self.assertIsNone(result["planogramComplianceScore"])
        self.assertIsNone(result["presenceScore"])
        self.assertEqual(result["planogramComplianceStatus"], "UNAVAILABLE")
        self.assertEqual(result["blockComplianceScore"], 100)
        self.assertAlmostEqual(result["evaluationCoverage"], 100 / 3)

    def test_repeated_sku_shortage_preserves_the_matching_sequence(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2), block("a", 1, 3)],
            [detection("b", "b", 0, 0), detection("a", "a", 20, 0)],
        )
        self.assertAlmostEqual(score, 200 / 3)
        self.assertEqual(
            [b["status"] for b in result["expectedBlocks"]], ["MISSING", "CORRECT", "CORRECT"]
        )

    def test_unavailable_separator_does_not_make_nonadjacent_blocks_ambiguous(self):
        result, _, score, _, _ = self.compare(
            [block("a", 1, 1), block("b", 1, 2), block("a", 1, 3)],
            [detection("a", "a", 0, 0)],
            candidate_ids=["a"],
        )
        self.assertEqual(result["ambiguousBlocks"], 0)
        self.assertIsNone(score)

    def test_expected_row_outside_layout_is_unavailable(self):
        result, _, score, _, _ = self.compare(
            [block("a", 2, 1)],
            [detection("a", "a", 0, 0)],
            rows=1,
        )
        self.assertIsNone(score)
        self.assertEqual(result["blockComplianceStatus"], "UNAVAILABLE")

    def test_unknown_or_zero_total_facings_has_no_overall_score(self):
        for quantity in (None, 0):
            with self.subTest(quantity=quantity):
                result, _, score, _, _ = self.compare(
                    [block("a", 1, 1, quantity)],
                    [detection("a", "a", 0, 0)],
                )
                self.assertIsNone(score)
                self.assertEqual(result["blockComplianceScore"], 100)

    def test_duplicate_detection_is_rejected(self):
        with self.assertRaises(ValueError):
            self.compare(
                [block("a", 1, 1)], [detection("same", "a", 0, 0), detection("same", "a", 20, 0)]
            )


if __name__ == "__main__":
    unittest.main()
