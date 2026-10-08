"""Synthetic unit inputs only; no model or infrastructure runs."""
import itertools
import unittest
from core.compliance import compare_planogram, observe_geometry


def product(pid='a', quantity=1, **fields):
    return {'productId': pid, 'expectedQuantity': quantity, **fields}


def detection(oid='1', pid='a', x=0, y=0, h=10):
    return {'objectID': oid, 'productID': pid, 'bbox': {'x': x, 'y': y, 'w': 10, 'h': h}}


class ComplianceTest(unittest.TestCase):
    def compare(self, products, detections, **fields):
        return compare_planogram({'products': products, **fields}, detections)

    def test_perfect_quantity_match(self):
        result, _, score, recognition, _ = self.compare([product()], [detection()])
        self.assertEqual(score, 100)
        self.assertEqual(recognition, 100)
        self.assertEqual(result['missingUnits'], 0)

    def test_missing_product(self):
        result, _, score, _, _ = self.compare([product('a'), product('b')], [detection()])
        self.assertEqual(result['missingProductCount'], 1)
        self.assertEqual(result['missingUnits'], 1)
        self.assertEqual(score, 50)

    def test_extra_product(self):
        result, objects, score, _, _ = self.compare([product()], [detection(), detection('2', 'b')])
        self.assertEqual(result['extraUnits'], 1)
        self.assertEqual(objects['2']['complianceStatus'], 'EXTRA')
        self.assertEqual(score, 100)  # Coverage excludes extras, reported separately.

    def test_wrong_row_is_not_fabricated_as_misplacement(self):
        result, objects, score, _, _ = self.compare([product(expectedRow=2)], [detection()])
        self.assertEqual(objects['1']['detectedRowIndex'], 1)
        self.assertIsNone(result['misplacedCount'])
        self.assertIsNone(score)
        self.assertEqual(result['products'][0]['placementStatus'], 'UNAVAILABLE')

    def test_wrong_order_is_not_fabricated_as_misplacement(self):
        result, objects, score, _, _ = self.compare([product(expectedOrder=2)], [detection()])
        self.assertEqual(objects['1']['detectedOrderIndex'], 1)
        self.assertIsNone(score)
        self.assertIsNone(result['misplacedCount'])

    def test_unknown_product(self):
        result, objects, score, recognition, _ = self.compare([product()], [detection(pid='UNKNOWN')])
        self.assertEqual(result['unknownCount'], 1)
        self.assertEqual(objects['1']['complianceStatus'], 'UNKNOWN')
        self.assertEqual(result['extraUnits'], 0)
        self.assertEqual(score, 0)
        self.assertEqual(recognition, 0)

    def test_quantity_shortage(self):
        result, _, score, _, _ = self.compare([product(quantity=3)], [detection()])
        self.assertEqual(result['missingUnits'], 2)
        self.assertAlmostEqual(score, 100 / 3)
        self.assertEqual(result['products'][0]['status'], 'SHORTAGE')

    def test_multiple_detections_do_not_satisfy_other_products(self):
        result, _, score, _, _ = self.compare([product(quantity=2), product('b')], [detection('1'), detection('2'), detection('3')])
        self.assertEqual(result['matchedUnits'], 2)
        self.assertEqual(result['extraUnits'], 1)
        self.assertEqual(result['missingUnits'], 1)
        self.assertAlmostEqual(score, 200 / 3)

    def test_empty_detections(self):
        result, _, score, recognition, _ = self.compare([product(quantity=2)], [])
        self.assertEqual(result['missingUnits'], 2)
        self.assertEqual(score, 0)
        self.assertIsNone(recognition)

    def test_no_expected_products(self):
        result, _, score, _, _ = self.compare([], [detection()])
        self.assertIsNone(score)
        self.assertEqual(result['extraUnits'], 1)

    def test_row_inference_determinism(self):
        detections = [detection('1', y=0), detection('2', x=20, y=1), detection('3', y=30)]
        baseline = observe_geometry(detections)
        for permutation in itertools.permutations(detections):
            self.assertEqual(observe_geometry(permutation), baseline)
        self.assertEqual(baseline['1'][0], 1)
        self.assertEqual(baseline['3'][0], 2)

    def test_order_inference_uses_horizontal_center(self):
        detections = [detection('right', x=50), detection('left', x=0), detection('unknown', 'UNKNOWN', x=20)]
        baseline = observe_geometry(detections)
        for permutation in itertools.permutations(detections):
            self.assertEqual(observe_geometry(permutation), baseline)
        self.assertEqual(baseline['left'][1], 1)
        self.assertEqual(baseline['right'][1], 2)
        self.assertIsNone(baseline['unknown'][1])

    def test_zero_quantity(self):
        result, _, score, _, _ = self.compare([product(quantity=0)], [detection()])
        self.assertEqual(result['extraUnits'], 1)
        self.assertEqual(result['missingProductCount'], 0)
        self.assertIsNone(score)  # Zero denominator is not a 100% score.

    def test_unspecified_quantity_assesses_presence_only(self):
        result, _, score, _, _ = self.compare([product(quantity=None)], [])
        self.assertEqual(result['missingProductCount'], 1)
        self.assertIsNone(result['missingUnits'])
        self.assertIsNone(score)

    def test_duplicate_expected_product_rejected(self):
        with self.assertRaises(ValueError):
            self.compare([product(), product()], [])

    def test_duplicate_detection_rejected(self):
        with self.assertRaises(ValueError):
            self.compare([product()], [detection(), detection()])

    def test_missing_reference_does_not_claim_missing_product(self):
        result, _, score, _, _ = compare_planogram({'products': [product()]}, [], candidate_ids=[])
        self.assertEqual(result['products'][0]['status'], 'UNAVAILABLE')
        self.assertIsNone(result['missingUnits'])
        self.assertIsNone(score)

    def test_configured_kpis_are_not_overridden(self):
        result, _, score, _, _ = self.compare([product()], [detection()], kpiRules={'unknown-rule': 1})
        self.assertEqual(result['quantityScore'], 100)
        self.assertIsNone(score)

    def test_position_text_is_not_interpreted(self):
        result, _, score, _, _ = self.compare([product(expectedPosition='A1')], [detection()])
        self.assertEqual(result['products'][0]['expectedPosition'], 'A1')
        self.assertIsNone(score)


if __name__ == '__main__':
    unittest.main()
