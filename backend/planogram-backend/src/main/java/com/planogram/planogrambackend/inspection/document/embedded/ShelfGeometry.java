package com.planogram.planogrambackend.inspection.document.embedded;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Normalized coordinates on the uploaded image, confirmed by the inspector. */
public record ShelfGeometry(String version, Integer imageWidth, Integer imageHeight,
                            Zone zone, List<Divider> dividers, Boolean confirmed) {
    public record Zone(Double x1, Double y1, Double x2, Double y2) {}
    public record Divider(Double leftY, Double rightY) {}

    public ShelfGeometry validatedCopy() {
        if (!"confirmed-shelves-v1".equals(version) || !Boolean.TRUE.equals(confirmed)
                || imageWidth == null || imageHeight == null
                || imageWidth < 1 || imageHeight < 1 || imageWidth > 50000 || imageHeight > 50000
                || zone == null || dividers == null || dividers.size() > 30) invalid();
        if (!unit(zone.x1()) || !unit(zone.x2()) || !unit(zone.y1()) || !unit(zone.y2())
                || zone.x2() - zone.x1() < 0.02 || zone.y2() - zone.y1() < 0.02) invalid();
        double left = zone.y1(), right = zone.y1();
        for (Divider line : dividers) {
            if (line == null || !unit(line.leftY()) || !unit(line.rightY())
                    || line.leftY() - left < 0.002 || line.rightY() - right < 0.002
                    || zone.y2() - line.leftY() < 0.002 || zone.y2() - line.rightY() < 0.002) invalid();
            left = line.leftY(); right = line.rightY();
        }
        return new ShelfGeometry(version, imageWidth, imageHeight, zone, List.copyOf(dividers), true);
    }

    private static boolean unit(Double value) {
        return value != null && Double.isFinite(value) && value >= 0 && value <= 1;
    }
    private static void invalid() {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Confirm valid shelf boundaries inside the image zone; dividers must not cross");
    }
}
