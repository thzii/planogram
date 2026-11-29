"""Assign detections to confirmed physical shelf regions, including stacked items."""

import math

from core.comparison.geometry import _bbox


def validate_geometry(geometry, width=None, height=None):
    def unit(value):
        return type(value) in (int, float) and math.isfinite(value) and 0 <= value <= 1

    if (
        not isinstance(geometry, dict)
        or geometry.get("version") != "confirmed-shelves-v1"
        or geometry.get("confirmed") is not True
    ):
        raise ValueError("Shelf geometry must be confirmed and use a supported version")
    iw, ih = geometry.get("imageWidth"), geometry.get("imageHeight")
    if any(type(v) is not int or not 1 <= v <= 50000 for v in (iw, ih)):
        raise ValueError("Shelf geometry image dimensions are invalid")
    if (width is not None and width != iw) or (height is not None and height != ih):
        raise ValueError("Confirmed shelf geometry does not match the uploaded image dimensions")
    z = geometry.get("zone") or {}
    if (
        not all(unit(z.get(k)) for k in ("x1", "y1", "x2", "y2"))
        or z["x2"] - z["x1"] < 0.02
        or z["y2"] - z["y1"] < 0.02
    ):
        raise ValueError("Shelf zone must be a valid rectangle inside the image")
    lines = geometry.get("dividers")
    if not isinstance(lines, list) or len(lines) > 30:
        raise ValueError("Shelf dividers must be a list of at most 30 lines")
    left = right = z["y1"]
    for line in lines:
        if not isinstance(line, dict) or not all(unit(line.get(k)) for k in ("leftY", "rightY")):
            raise ValueError("Shelf divider coordinates are invalid")
        ly, ry = line["leftY"], line["rightY"]
        if min(ly - left, ry - right, z["y2"] - ly, z["y2"] - ry) < 0.002 - 1e-10:
            raise ValueError("Shelf dividers cross or leave the confirmed zone")
        left, right = ly, ry
    return geometry


def zone_pixels(geometry):
    z = geometry["zone"]
    return (
        math.floor(z["x1"] * geometry["imageWidth"]),
        math.floor(z["y1"] * geometry["imageHeight"]),
        math.ceil(z["x2"] * geometry["imageWidth"]),
        math.ceil(z["y2"] * geometry["imageHeight"]),
    )


def confirmed_groups(detections, geometry):
    validate_geometry(geometry)
    width, height = geometry["imageWidth"], geometry["imageHeight"]
    zone = geometry["zone"]
    lines = [
        {"leftY": zone["y1"], "rightY": zone["y1"]},
        *geometry["dividers"],
        {"leftY": zone["y2"], "rightY": zone["y2"]},
    ]
    groups = [[] for _ in range(len(lines) - 1)]
    uncertain = False
    for detection in detections:
        x, y, w, h = _bbox(detection)
        # Integrate vertical intersection over the width of the box. Sloped
        # boundaries are evaluated at multiple x positions, not only the center.
        scores = [0.0] * len(groups)
        for sample in range(9):
            nx = (x + w * (sample + 0.5) / 9) / width
            if not zone["x1"] <= nx <= zone["x2"]:
                continue
            t = (nx - zone["x1"]) / (zone["x2"] - zone["x1"])
            boundaries = [(line["leftY"] * (1 - t) + line["rightY"] * t) * height for line in lines]
            for row in range(len(groups)):
                scores[row] += max(0, min(y + h, boundaries[row + 1]) - max(y, boundaries[row])) / (
                    9 * h
                )
        ranked = sorted(range(len(groups)), key=lambda i: scores[i], reverse=True)
        best = ranked[0]
        if scores[best] < 0.6 or (len(ranked) > 1 and scores[best] - scores[ranked[1]] < 0.2):
            uncertain = True
        groups[best].append(detection)
    for group in groups:
        # x first keeps vertical copies in the same horizontal SKU block.
        group.sort(key=lambda d: (_bbox(d)[0] + _bbox(d)[2] / 2, _bbox(d)[1], d["objectID"]))
    return groups, uncertain
