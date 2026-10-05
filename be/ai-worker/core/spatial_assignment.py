"""Deterministic spatial row/order assignment from detected bounding boxes."""
from __future__ import annotations

import logging
from dataclasses import dataclass, field
from statistics import median
from typing import Sequence

from domain.models import DetectedObject

logger = logging.getLogger(__name__)


@dataclass(frozen=True)
class SpatialPosition:
    """One-based row and left-to-right order for an input detection."""

    detection_index: int
    detected_row: int
    detected_order: int


@dataclass(frozen=True)
class _IndexedDetection:
    index: int
    detection: DetectedObject


@dataclass
class _RowCluster:
    creation_index: int
    members: list[_IndexedDetection] = field(default_factory=list)

    @property
    def center_y(self) -> float:
        return float(median(item.detection.bbox.center_y for item in self.members))

    @property
    def heights(self) -> list[int]:
        return [item.detection.bbox.h for item in self.members]


class SpatialAssigner:
    """Group detections by adaptive center-Y distance, then order by center-X."""

    def __init__(self, center_y_factor: float = 0.5) -> None:
        if center_y_factor <= 0:
            raise ValueError("center_y_factor must be greater than 0")
        self.center_y_factor = center_y_factor

    def assign(self, detections: Sequence[DetectedObject]) -> list[SpatialPosition]:
        if not detections:
            return []

        indexed = [
            _IndexedDetection(index=index, detection=detection)
            for index, detection in enumerate(detections)
        ]
        indexed.sort(
            key=lambda item: (
                item.detection.bbox.center_y,
                item.detection.bbox.center_x,
                item.index,
            )
        )

        clusters: list[_RowCluster] = []
        for item in indexed:
            compatible: list[tuple[float, float, int, _RowCluster]] = []
            for cluster in clusters:
                height_scale = max(
                    1.0,
                    float(median([*cluster.heights, item.detection.bbox.h])),
                )
                center_distance = abs(item.detection.bbox.center_y - cluster.center_y)
                if center_distance <= self.center_y_factor * height_scale:
                    compatible.append(
                        (
                            center_distance / height_scale,
                            cluster.center_y,
                            cluster.creation_index,
                            cluster,
                        )
                    )

            if compatible:
                compatible.sort(key=lambda candidate: candidate[:3])
                compatible[0][3].members.append(item)
            else:
                clusters.append(
                    _RowCluster(
                        creation_index=len(clusters),
                        members=[item],
                    )
                )

        clusters.sort(
            key=lambda cluster: (
                cluster.center_y,
                min(member.index for member in cluster.members),
            )
        )

        positions: list[SpatialPosition | None] = [None] * len(detections)
        for row_number, cluster in enumerate(clusters, start=1):
            row_members = sorted(
                cluster.members,
                key=lambda item: (
                    item.detection.bbox.center_x,
                    item.detection.bbox.x,
                    item.index,
                ),
            )
            for order_number, item in enumerate(row_members, start=1):
                positions[item.index] = SpatialPosition(
                    detection_index=item.index,
                    detected_row=row_number,
                    detected_order=order_number,
                )

        logger.debug(
            "Spatial assignment: detections=%d rows=%d row_sizes=%s",
            len(detections),
            len(clusters),
            [len(cluster.members) for cluster in clusters],
        )
        return [position for position in positions if position is not None]
