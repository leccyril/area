package dev.perimeter.adapter.outbound.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.perimeter.core.entity.Polygon;
import dev.perimeter.core.entity.Zone;
import dev.perimeter.core.entity.ZoneClass;
import dev.perimeter.core.port.ZoneStore;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcZoneStore implements ZoneStore {

    private static final String MULTI_POLYGON = "MultiPolygon";

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public JdbcZoneStore(JdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public List<Zone> findAll() {
        return jdbc.query("SELECT zone_id, name, zone_class, geometry FROM zone ORDER BY zone_id",
                (row, index) -> new Zone(row.getString("zone_id"), row.getString("name"),
                        ZoneClass.valueOf(row.getString("zone_class")), readPolygons(row.getString("geometry"))));
    }

    private List<Polygon> readPolygons(String geometryJson) {
        JsonNode geometry = readTree(geometryJson);
        JsonNode coordinates = geometry.get("coordinates");
        List<Polygon> polygons = new ArrayList<>();
        if (MULTI_POLYGON.equals(geometry.get("type").asText())) {
            coordinates.forEach(polygon -> polygons.add(readPolygon(polygon)));
        } else {
            polygons.add(readPolygon(coordinates));
        }
        return polygons;
    }

    private static Polygon readPolygon(JsonNode ringsNode) {
        List<List<double[]>> rings = new ArrayList<>();
        ringsNode.forEach(ringNode -> {
            List<double[]> ring = new ArrayList<>();
            ringNode.forEach(point -> ring.add(new double[] {point.get(0).asDouble(), point.get(1).asDouble()}));
            rings.add(ring);
        });
        return Polygon.ofRings(rings);
    }

    private JsonNode readTree(String json) {
        try {
            return mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Zone geometry is not valid JSON", e);
        }
    }
}
