"""Run the worker's configured detector on a local image and save a preview."""

import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from core.config import config
from detector.yolo_detector import YOLODetector


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image", type=Path)
    parser.add_argument("--output", type=Path, default=Path("training/artifacts/inference"))
    args = parser.parse_args()
    with Image.open(args.image) as image:
        rgb = image.convert("RGB")
    detector = YOLODetector()
    detector.load_model()
    objects = detector.detect(np.asarray(rgb))
    draw = ImageDraw.Draw(rgb)
    for obj in objects:
        box = obj.bbox
        draw.rectangle((box.x, box.y, box.x + box.w, box.y + box.h), outline="red", width=2)
        draw.text((box.x, box.y), f"{obj.confidence:.2f}", fill="red")
    args.output.mkdir(parents=True, exist_ok=True)
    rgb.save(args.output / "predictions.jpg")
    summary = {
        "image": str(args.image.resolve()),
        "model": config.DETECTOR_MODEL_PATH,
        "version": config.DETECTOR_MODEL_VERSION,
        "imgsz": config.DETECTOR_IMAGE_SIZE,
        "max_det": config.DETECTOR_MAX_DETECTIONS,
        "confidence": config.DETECTOR_CONF_THRESHOLD,
        "detections": len(objects),
        "objects": [obj.model_dump() for obj in objects],
    }
    (args.output / "summary.json").write_text(json.dumps(summary, indent=2) + "\n")
    print(f"{config.DETECTOR_MODEL_VERSION}: {len(objects)} detections; output: {args.output}")


if __name__ == "__main__":
    main()
