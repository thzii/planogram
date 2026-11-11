"""Temporary standalone DINOv2 smoke test. Not part of production pipeline."""

from __future__ import annotations

import math
from pathlib import Path

import cv2
import numpy as np

from core.config import config
from recognizer.dinov2_recognizer import DinoV2Recognizer

IMAGE_PATH = Path(__file__).resolve().parent / "_smoke_bus.jpg"


def load_one_crop(path: Path) -> np.ndarray:
    bgr = cv2.imread(str(path))
    if bgr is None:
        raise FileNotFoundError(f"Cannot read image: {path}")
    rgb = cv2.cvtColor(bgr, cv2.COLOR_BGR2RGB)
    h, w = rgb.shape[:2]
    # Center crop of the demo image (one real crop)
    side = min(h, w) // 2
    y0 = (h - side) // 2
    x0 = (w - side) // 2
    return rgb[y0 : y0 + side, x0 : x0 + side]


def main() -> int:
    if not IMAGE_PATH.exists():
        print(f"FAIL: image not found: {IMAGE_PATH}")
        return 1

    crop = load_one_crop(IMAGE_PATH)
    print(
        f"crop_shape={crop.shape} model={config.RECOGNIZER_MODEL_NAME} device={config.RECOGNIZER_DEVICE}"
    )

    recognizer = DinoV2Recognizer()
    print("Loading DINOv2 via DinoV2Recognizer...")
    recognizer.load_model()

    embeddings = recognizer.extract_embeddings([crop])
    if not embeddings or not embeddings[0]:
        print("FAIL: embedding empty")
        return 1

    emb = embeddings[0]
    dim = len(emb)  # reported from runtime
    if any(not math.isfinite(v) for v in emb):
        print("FAIL: non-finite embedding values")
        return 1

    norm = math.sqrt(sum(v * v for v in emb))
    print(f"embedding_dim={dim}")
    print(f"l2_norm={norm:.6f}")
    print(f"sample_values={emb[:5]}")

    if abs(norm - 1.0) > 1e-3:
        print(f"FAIL: L2 norm not ~1.0 ({norm})")
        return 1

    print("SMOKE: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
