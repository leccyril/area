package dev.perimeter.core.entity;

import java.util.List;

public record Zone(String zoneId, String name, ZoneClass zoneClass, List<Polygon> polygons) {

    public boolean raisesAlerts() {
        return zoneClass == ZoneClass.RESTRICTED;
    }

    public boolean contains(double lat, double lon) {
        return polygons.stream().anyMatch(polygon -> polygon.contains(lat, lon));
    }
}
