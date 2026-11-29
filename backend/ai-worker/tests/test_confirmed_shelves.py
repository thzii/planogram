import unittest

from core.comparison.shelves import confirmed_groups, validate_geometry
from core.compliance import compare_planogram


def geometry(lines=None):
    return {
        "version": "confirmed-shelves-v1",
        "imageWidth": 1000,
        "imageHeight": 1000,
        "zone": {"x1": 0, "y1": 0, "x2": 1, "y2": 1},
        "dividers": lines if lines is not None else [{"leftY": 0.5, "rightY": 0.5}],
        "confirmed": True,
    }


def detection(oid, pid, x, y, w=80, h=150):
    return {"objectID": oid, "productID": pid, "bbox": {"x": x, "y": y, "w": w, "h": h}}


class ConfirmedShelfTests(unittest.TestCase):
    def test_stacked_boxes_are_one_shelf_and_one_sku_block(self):
        ds = [
            detection("a-top1", "a", 10, 70),
            detection("a-top2", "a", 100, 70),
            detection("a-bottom1", "a", 10, 250),
            detection("a-bottom2", "a", 100, 250),
            detection("b", "b", 350, 250),
            detection("c", "c", 10, 650),
        ]
        pg = {
            "layout": {"rows": 2},
            "shelfGeometry": geometry(),
            "products": [
                {"productId": "a", "expectedRow": 1, "expectedOrder": 1, "expectedQuantity": 4},
                {"productId": "b", "expectedRow": 1, "expectedOrder": 2, "expectedQuantity": 1},
                {"productId": "c", "expectedRow": 2, "expectedOrder": 1, "expectedQuantity": 1},
            ],
        }
        result, placements, score, _, _ = compare_planogram(pg, ds)
        self.assertEqual(score, 100)
        self.assertEqual(result["totalObservedBlocks"], 3)
        self.assertEqual(result["observedBlocks"][0]["actualQuantity"], 4)
        self.assertEqual({placements[d["objectID"]]["detectedRowIndex"] for d in ds[:5]}, {1})

    def test_empty_middle_shelf_does_not_shift_bottom_shelf(self):
        g = geometry([{"leftY": 0.33, "rightY": 0.33}, {"leftY": 0.66, "rightY": 0.66}])
        groups, uncertain = confirmed_groups(
            [detection("top", "a", 10, 20), detection("bottom", "b", 10, 750)], g
        )
        self.assertEqual([len(row) for row in groups], [1, 0, 1])
        self.assertFalse(uncertain)

    def test_sloped_shelf_uses_local_boundary_height(self):
        groups, uncertain = confirmed_groups(
            [detection("left", "a", 20, 450, h=100), detection("right", "b", 850, 440, h=100)],
            geometry([{"leftY": 0.4, "rightY": 0.65}]),
        )
        self.assertEqual([d["objectID"] for d in groups[0]], ["right"])
        self.assertEqual([d["objectID"] for d in groups[1]], ["left"])
        self.assertFalse(uncertain)

    def test_boundary_straddling_blocks_withhold_placement_score(self):
        ds = [detection("a", "a", 20, 425)]
        pg = {
            "layout": {"rows": 2},
            "shelfGeometry": geometry(),
            "products": [
                {"productId": "a", "expectedRow": 1, "expectedOrder": 1, "expectedQuantity": 1}
            ],
        }
        result, _, score, _, _ = compare_planogram(pg, ds)
        self.assertIsNone(score)
        self.assertEqual(result["expectedBlocks"][0]["status"], "UNAVAILABLE")

    def test_crossing_unconfirmed_or_mismatched_geometry_is_rejected(self):
        for g in [
            geometry([{"leftY": 0.3, "rightY": 0.7}, {"leftY": 0.7, "rightY": 0.3}]),
            {**geometry(), "confirmed": False},
            {**geometry(), "imageWidth": float("nan")},
        ]:
            with self.assertRaises(ValueError):
                validate_geometry(g)
        with self.assertRaises(ValueError):
            validate_geometry(geometry(), 800, 1000)


if __name__ == "__main__":
    unittest.main()
