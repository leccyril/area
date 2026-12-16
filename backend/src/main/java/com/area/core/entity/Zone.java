package com.area.core.entity;

import static com.area.common.Constants.*;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.Transient;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
public class Zone {

    @Id
    @Column(name = "zone_id")
    private String id;

    private String name;

    @Enumerated(EnumType.STRING)
    private ZoneClass zoneClass;

    @JdbcTypeCode(SqlTypes.JSON)
    private JsonNode geometry;

    @Transient
    private List<Polygon> polygons = List.of();

    protected Zone() {
    }

    @PostLoad
    void readGeometry() {
        var coordinates = geometry.get(GEOJSON_COORDINATES);
        var parts = new ArrayList<Polygon>();
        if (GEOJSON_MULTI_POLYGON.equals(geometry.get(GEOJSON_TYPE).asText())) {
            coordinates.forEach(polygon -> parts.add(readPolygon(polygon)));
        } else {
            parts.add(readPolygon(coordinates));
        }
        polygons = List.copyOf(parts);
    }

    public boolean raisesAlerts() {
        return zoneClass == ZoneClass.RESTRICTED;
    }

    public boolean contains(double lat, double lon) {
        return polygons.stream().anyMatch(polygon -> polygon.contains(lat, lon));
    }

    public String zoneId() {
        return id;
    }

    public String name() {
        return name;
    }

    public ZoneClass zoneClass() {
        return zoneClass;
    }

    public List<Polygon> polygons() {
        return polygons;
    }

    private static Polygon readPolygon(JsonNode ringsNode) {
        var rings = new ArrayList<List<double[]>>();
        ringsNode.forEach(ringNode -> {
            var ring = new ArrayList<double[]>();
            ringNode.forEach(point -> ring.add(new double[] {point.get(0).asDouble(), point.get(1).asDouble()}));
            rings.add(ring);
        });
        return Polygon.ofRings(rings);
    }
}
