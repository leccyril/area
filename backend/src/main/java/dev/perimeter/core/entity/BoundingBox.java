package dev.perimeter.core.entity;

public record BoundingBox(double minLon, double minLat, double maxLon, double maxLat) {

    public boolean crossesAntimeridian() {
        return minLon > maxLon;
    }
}
