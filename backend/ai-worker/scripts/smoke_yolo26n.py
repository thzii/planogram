"""Temporary standalone YOLO26n smoke test. Not part of production pipeline."""

from __future__ import annotations

import math
import sys
import urllib.request
from pathlib import Path

from ultralytics import YOLO

MODEL = "yolo26n.pt"
DEMO_URL = "https://ultralytics.com/images/bus.jpg"
DEMO_PATH = Path(__file__).resolve().parent / "_smoke_bus.jpg"


def ensure_image(path: Path) -> Path:
    if path.exists():
        return path
    print(f"Downloading demo image to {path} ...")
    urllib.request.urlretrieve(DEMO_URL, path)
    return path


def main() -> int:
    image_path = Path(sys.argv[1]) if len(sys.argv) > 1 else ensure_image(DEMO_PATH)
    if not image_path.exists():
        print(f"FAIL: image not found: {image_path}")
        return 1

    print(f"Loading model: {MODEL}")
    model = YOLO(MODEL)

    print(f"Running inference (CPU) on: {image_path}")
    results = model.predict(
        source=str(image_path),
        conf=0.25,
        imgsz=640,
        device="cpu",
        verbose=False,
    )

    dets = []
    for result in results:
        h, w = result.orig_shape
        boxes = result.boxes
        if boxes is None:
            continue
        for box in boxes:
            x1, y1, x2, y2 = box.xyxy[0].tolist()
            conf = float(box.conf[0])
            class_id = int(box.cls[0])
            class_name = result.names[class_id]

            vals = (x1, y1, x2, y2, conf)
            if not all(math.isfinite(v) for v in vals):
                print(f"FAIL: non-finite values: {vals}")
                return 1
            if not (0 <= x1 < x2 <= w and 0 <= y1 < y2 <= h):
                print(f"FAIL: bbox out of bounds: {[x1, y1, x2, y2]} vs {w}x{h}")
                return 1
            if not (0.0 <= conf <= 1.0):
                print(f"FAIL: confidence out of range: {conf}")
                return 1
            if class_name is None or class_name == "":
                print(f"FAIL: invalid class name for id={class_id}")
                return 1

            dets.append(
                {
                    "class_id": class_id,
                    "class_name": class_name,
                    "confidence": round(conf, 4),
                    "bbox_xywh": [int(x1), int(y1), int(x2 - x1), int(y2 - y1)],
                }
            )

    print(f"detections={len(dets)}")
    print("sample=", dets[:3])
    if len(dets) < 1:
        print("FAIL: no detections returned")
        return 1

    print("SMOKE: PASS")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
