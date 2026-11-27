"""Geometry operations for planogram comparison."""

from statistics import median

from core.comparison.rules import _known


def _bbox(detection):
    box = detection.get("bbox") or {}
    values = tuple(box.get(field) for field in ("x", "y", "w", "h"))
    if any(type(value) not in (int, float) for value in values) or values[2] <= 0 or values[3] <= 0:
        raise ValueError(f"Invalid bbox for {detection.get('objectID')}")
    return values


def _vertical_affinity(left, right):
    _, ly, _, lh = _bbox(left)
    _, ry, _, rh = _bbox(right)
    overlap = max(0.0, min(ly + lh, ry + rh) - max(ly, ry))
    overlap_ratio = overlap / min(lh, rh)
    center_distance = abs((ly + lh / 2) - (ry + rh / 2))
    center_score = 1.0 - center_distance / max(lh, rh)
    return max(overlap_ratio, center_score)


def _infer_geometry(detections):
    """Cluster visible objects into rows without using expected SKU placement."""
    object_ids = [d.get("objectID") for d in detections]
    if any(not object_id for object_id in object_ids) or len(set(object_ids)) != len(object_ids):
        raise ValueError("Detection objectID values must be present and unique")
    for detection in detections:
        _bbox(detection)

    ordered = sorted(
        detections,
        key=lambda d: (
            _bbox(d)[1] + _bbox(d)[3] / 2,
            _bbox(d)[0] + _bbox(d)[2] / 2,
            d["objectID"],
        ),
    )
    groups = []
    uncertain = False
    for detection in ordered:
        candidates = []
        for index, group in enumerate(groups):
            affinity = median(_vertical_affinity(detection, member) for member in group)
            if affinity >= 0.35:
                candidates.append((affinity, index))
        if not candidates:
            groups.append([detection])
            continue
        candidates.sort(reverse=True)
        if len(candidates) > 1 and candidates[0][0] - candidates[1][0] < 0.15:
            uncertain = True
        groups[candidates[0][1]].append(detection)

    groups.sort(key=lambda group: median(_bbox(item)[1] + _bbox(item)[3] / 2 for item in group))
    observations = {}
    for group_index, group in enumerate(groups, 1):
        left_to_right = sorted(
            group,
            key=lambda d: (
                _bbox(d)[0] + _bbox(d)[2] / 2,
                _bbox(d)[1] + _bbox(d)[3] / 2,
                d["objectID"],
            ),
        )
        recognized_order = 0
        for detection in left_to_right:
            if _known(detection.get("productID")):
                recognized_order += 1
                order = recognized_order
            else:
                order = None
            observations[detection["objectID"]] = (group_index, order)
        group[:] = left_to_right
    return observations, groups, uncertain


def observe_geometry(detections):
    """Backward-compatible geometry view used by existing callers/tests."""
    observations, _, _ = _infer_geometry(detections)
    return observations
