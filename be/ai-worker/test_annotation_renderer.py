"""Unit tests for exportable shelf-image annotations."""
from __future__ import annotations

import unittest

import numpy as np

from annotation_renderer import encode_jpeg, product_labels, render_annotated_image
from domain.models import BoundingBox, ComparisonItem, ComplianceStatus


class AnnotationRendererTest(unittest.TestCase):
    def test_draws_status_box_without_mutating_original(self):
        original = np.zeros((120, 160, 3), dtype=np.uint8)
        item = ComparisonItem(
            status=ComplianceStatus.CORRECT,
            product_id="product-a",
            detection_id="detection-a",
            bbox=BoundingBox(x=20, y=30, w=50, h=60),
            confidence=0.91,
        )

        annotated = render_annotated_image(
            original,
            [item],
            {"product-a": "SKU-A"},
        )

        self.assertFalse(np.array_equal(annotated, original))
        self.assertTrue(np.all(original == 0))
        self.assertGreater(len(encode_jpeg(annotated)), 0)

    def test_missing_item_has_no_box_and_product_labels_prefer_sku(self):
        original = np.zeros((80, 100, 3), dtype=np.uint8)
        missing = ComparisonItem(
            status=ComplianceStatus.MISSING,
            product_id="product-a",
        )
        planogram = {
            "products": [
                {
                    "productId": "product-a",
                    "skuCode": "SKU-A",
                    "productName": "Product A",
                }
            ]
        }

        annotated = render_annotated_image(original, [missing], product_labels(planogram))

        self.assertTrue(np.array_equal(annotated, original))
        self.assertEqual(product_labels(planogram), {"product-a": "SKU-A"})


if __name__ == "__main__":
    unittest.main()
