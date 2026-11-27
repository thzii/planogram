"""Real-model regression for the local two-row, 18-bottle shelf image only."""

import argparse

from PIL import Image

from core.comparison.geometry import _infer_geometry
from detector.yolo_detector import YOLODetector


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("image", help="The local shelf fixture with nine bottles per row")
    args = parser.parse_args()
    with Image.open(args.image) as image:
        width, height = image.size
    detector = YOLODetector()
    detector.load_model()
    boxes = detector.detect(args.image)
    assert len(boxes) == 18, f"Expected 18 bottles, got {len(boxes)}"
    # Count alone cannot catch a missed bottle balanced by a duplicate fragment.
    # Every bottle on this fixture occupies >32% of image height.
    assert all(b.bbox.h / height > 0.32 for b in boxes), "Partial bottle detected"
    assert all(
        0 <= b.bbox.x < b.bbox.x + b.bbox.w <= width
        and 0 <= b.bbox.y < b.bbox.y + b.bbox.h <= height
        for b in boxes
    ), "Box outside image"
    _, groups, uncertain = _infer_geometry(
        [{"objectID": str(i), "bbox": b.bbox.model_dump()} for i, b in enumerate(boxes)]
    )
    assert not uncertain, "Ambiguous row grouping"
    assert [len(g) for g in groups] == [9, 9], "Expected two rows of nine"
    for group in groups:
        # No two predicted bottles should substantially cover the same facing.
        for left, right in zip(group, group[1:]):
            a, b = left["bbox"], right["bbox"]
            overlap = max(0, min(a["x"] + a["w"], b["x"] + b["w"]) - max(a["x"], b["x"]))
            assert overlap / min(a["w"], b["w"]) < 0.15, "Duplicate facing"
    print("PASS: 18 whole-bottle boxes, two unambiguous rows of nine")


if __name__ == "__main__":
    main()
