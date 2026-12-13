package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.entity.AssetPosition;
import dev.perimeter.core.entity.BoundingBox;
import dev.perimeter.core.entity.Page;
import dev.perimeter.core.port.AssetStore;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAssetStore implements AssetStore {

    private static final String COLUMNS =
            "asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg, source, inside_zones";

    private static final String REGISTER = """
            INSERT INTO asset (asset_id)
            SELECT id FROM unnest(?::text[]) WITH ORDINALITY AS t(id, position) ORDER BY position
            ON CONFLICT (asset_id) DO NOTHING
            """;

    private static final String LOCK =
            "SELECT asset_id FROM asset WHERE asset_id = ANY(?::text[]) ORDER BY asset_id FOR UPDATE";

    private static final String SAVE = """
            INSERT INTO asset_position (asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg,
                                        source, inside_zones, updated_at)
            SELECT asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg, source,
                   string_to_array(zones, ','), now()
            FROM unnest(?::text[], ?::text[], ?::text[], ?::timestamptz[], ?::float8[], ?::float8[], ?::float8[],
                        ?::float8[], ?::text[], ?::text[])
                 AS t(asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg, source, zones)
            ON CONFLICT (asset_id) DO UPDATE SET
                kind = EXCLUDED.kind, report_id = EXCLUDED.report_id, observed_at = EXCLUDED.observed_at,
                lat = EXCLUDED.lat, lon = EXCLUDED.lon, speed_kn = EXCLUDED.speed_kn,
                heading_deg = EXCLUDED.heading_deg, source = EXCLUDED.source,
                inside_zones = EXCLUDED.inside_zones, updated_at = EXCLUDED.updated_at
            WHERE (asset_position.observed_at, asset_position.report_id) < (EXCLUDED.observed_at, EXCLUDED.report_id)
            """;

    private static final String IN_BOX = "SELECT " + COLUMNS + """
             FROM asset_position
            WHERE lat BETWEEN ? AND ? AND lon BETWEEN ? AND ?
            ORDER BY asset_id LIMIT ?
            """;

    private static final String IN_BOX_ACROSS_ANTIMERIDIAN = "SELECT " + COLUMNS + """
             FROM asset_position
            WHERE lat BETWEEN ? AND ? AND (lon >= ? OR lon <= ?)
            ORDER BY asset_id LIMIT ?
            """;

    private final JdbcTemplate jdbc;

    public JdbcAssetStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registerAndLock(List<String> assetIds) {
        String[] ids = assetIds.toArray(String[]::new);
        jdbc.update(REGISTER, statement -> statement.setArray(1, statement.getConnection().createArrayOf("text", ids)));
        jdbc.query(LOCK, statement -> statement.setArray(1, statement.getConnection().createArrayOf("text", ids)),
                (row, index) -> row.getString(1));
    }

    @Override
    public Map<String, AssetPosition> findPositions(Collection<String> assetIds) {
        String[] ids = assetIds.toArray(String[]::new);
        List<AssetPosition> rows = jdbc.query(
                "SELECT " + COLUMNS + " FROM asset_position WHERE asset_id = ANY(?::text[]) ORDER BY asset_id",
                statement -> statement.setArray(1, statement.getConnection().createArrayOf("text", ids)),
                JdbcAssetStore::mapPosition);
        Map<String, AssetPosition> byId = new LinkedHashMap<>();
        rows.forEach(position -> byId.put(position.assetId(), position));
        return byId;
    }

    @Override
    public void savePositions(List<AssetPosition> positions) {
        if (positions.isEmpty()) {
            return;
        }
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(SAVE);
            statement.setArray(1, SqlArrays.text(connection, positions, AssetPosition::assetId));
            statement.setArray(2, SqlArrays.text(connection, positions, AssetPosition::kind));
            statement.setArray(3, SqlArrays.text(connection, positions, AssetPosition::reportId));
            statement.setArray(4, SqlArrays.instants(connection, positions, AssetPosition::observedAt));
            statement.setArray(5, SqlArrays.numbers(connection, positions, AssetPosition::lat));
            statement.setArray(6, SqlArrays.numbers(connection, positions, AssetPosition::lon));
            statement.setArray(7, SqlArrays.numbers(connection, positions, AssetPosition::speedKn));
            statement.setArray(8, SqlArrays.numbers(connection, positions, AssetPosition::headingDeg));
            statement.setArray(9, SqlArrays.text(connection, positions, AssetPosition::source));
            statement.setArray(10, SqlArrays.text(connection, positions, p -> String.join(",", p.insideZones())));
            return statement;
        });
    }

    @Override
    public Optional<AssetPosition> findPosition(String assetId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM asset_position WHERE asset_id = ?",
                JdbcAssetStore::mapPosition, assetId).stream().findFirst();
    }

    @Override
    public Page<AssetPosition> findInBox(BoundingBox box, int limit) {
        String sql = box.crossesAntimeridian() ? IN_BOX_ACROSS_ANTIMERIDIAN : IN_BOX;
        List<AssetPosition> rows = jdbc.query(sql, JdbcAssetStore::mapPosition,
                box.minLat(), box.maxLat(), box.minLon(), box.maxLon(), limit + 1);
        return Page.ofOverfetched(rows, limit);
    }

    @Override
    public Page<AssetPosition> findInZone(String zoneId, int limit) {
        List<AssetPosition> rows = jdbc.query(
                "SELECT " + COLUMNS + " FROM asset_position WHERE ? = ANY(inside_zones) ORDER BY asset_id LIMIT ?",
                JdbcAssetStore::mapPosition, zoneId, limit + 1);
        return Page.ofOverfetched(rows, limit);
    }

    @Override
    public long count() {
        Long count = jdbc.queryForObject("SELECT count(*) FROM asset", Long.class);
        return count == null ? 0 : count;
    }

    private static AssetPosition mapPosition(ResultSet row, int index) throws SQLException {
        Array zones = row.getArray("inside_zones");
        return new AssetPosition(
                row.getString("asset_id"), row.getString("kind"), row.getString("report_id"),
                row.getTimestamp("observed_at").toInstant(), row.getDouble("lat"), row.getDouble("lon"),
                row.getObject("speed_kn", Double.class), row.getObject("heading_deg", Double.class),
                row.getString("source"), new TreeSet<>(List.of((String[]) zones.getArray())));
    }
}
