"""Render exportable detection/comparison annotations onto shelf images."""
from __future__ import annotations

from collections.abc import Mapping, Sequence

import cv2
import numpy as np

from domain.models import ComparisonItem, ComplianceStatus


STATUS_COLORS_RGB = {
    ComplianceStatus.CORRECT: (61, 139, 65),
    ComplianceStatus.MISPLACED: (232, 112, 42),
    ComplianceStatus.UNKNOWN: (220, 38, 38),
}


def product_labels(product_catalog: dict) -> dict[str, str]:
    """Build compact human-readable labels from the product catalog contract."""
    labels: dict[str, str] = {}
    for product in product_catalog.get("products") or []:
        product_id = str(product.get("productId") or "").strip()
        if not product_id:
            continue
        sku_code = str(product.get("skuCode") or "").strip()
        product_name = str(product.get("productName") or "").strip()
        labels[product_id] = sku_code or product_name or product_id
    return labels


def render_annotated_image(
    image_rgb: np.ndarray,
    comparison_items: Sequence[ComparisonItem],
    labels: Mapping[str, str] | None = None,
) -> np.ndarray:
    """Return an RGB copy with boxes and status/SKU/confidence labels."""
    if image_rgb.ndim != 3 or image_rgb.shape[2] != 3:
        raise ValueError("Annotated image input must be an RGB image")

    annotated = image_rgb.copy()
    height, width = annotated.shape[:2]
    label_map = labels or {}
    thickness = max(2, round(min(width, height) / 400))
    font_scale = max(0.45, min(0.9, min(width, height) / 900))

    for item in comparison_items:
        if item.bbox is None or item.status == ComplianceStatus.MISSING:
            continue

        color = STATUS_COLORS_RGB.get(item.status, STATUS_COLORS_RGB[ComplianceStatus.UNKNOWN])
        x1 = max(0, min(width - 1, item.bbox.x))
        y1 = max(0, min(height - 1, item.bbox.y))
        x2 = max(x1, min(width - 1, item.bbox.x + item.bbox.w))
        y2 = max(y1, min(height - 1, item.bbox.y + item.bbox.h))
        cv2.rectangle(annotated, (x1, y1), (x2, y2), color, thickness)

        product_label = (
            "UNKNOWN"
            if item.status == ComplianceStatus.UNKNOWN or not item.product_id
            else label_map.get(item.product_id, item.product_id)
        )
        confidence = "" if item.confidence is None else f" {item.confidence * 100:.0f}%"
        text = f"{item.status.value} | {product_label}{confidence}"
        (text_width, text_height), baseline = cv2.getTextSize(
            text,
            cv2.FONT_HERSHEY_SIMPLEX,
            font_scale,
            thickness,
        )
        label_top = max(0, y1 - text_height - baseline - 8)
        label_bottom = min(height - 1, label_top + text_height + baseline + 8)
        label_right = min(width - 1, x1 + text_width + 10)
        cv2.rectangle(
            annotated,
            (x1, label_top),
            (label_right, label_bottom),
            color,
            -1,
        )
        cv2.putText(
            annotated,
            text,
            (x1 + 5, label_bottom - baseline - 4),
            cv2.FONT_HERSHEY_SIMPLEX,
            font_scale,
            (255, 255, 255),
            thickness,
            cv2.LINE_AA,
        )

    return annotated


def encode_jpeg(image_rgb: np.ndarray, quality: int = 92) -> bytes:
    """Encode an RGB annotation result as a portable JPEG payload."""
    success, encoded = cv2.imencode(
        ".jpg",
        cv2.cvtColor(image_rgb, cv2.COLOR_RGB2BGR),
        [cv2.IMWRITE_JPEG_QUALITY, quality],
    )
    if not success:
        raise RuntimeError("Failed to encode annotated image")
    return encoded.tobytes()
