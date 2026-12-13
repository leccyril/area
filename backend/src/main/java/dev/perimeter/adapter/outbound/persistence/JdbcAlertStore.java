package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.entity.Alert;
import dev.perimeter.core.entity.AlertStatus;
import dev.perimeter.core.entity.Report;
import dev.perimeter.core.entity.Stats;
import dev.perimeter.core.port.AlertStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAlertStore implements AlertStore {

    private static final String SELECT = """
            SELECT alert_id, asset_id, zone_id, status, opened_at, trigger_report_id, trigger_observed_at,
                   claimed_by, claimed_at, resolved_by, resolved_at, resolution_note
            FROM alert
            """;

    private static final String OPEN = """
            INSERT INTO alert (asset_id, zone_id, status, trigger_report_id, trigger_observed_at)
            VALUES (?, ?, 'OPEN', ?, ?)
            ON CONFLICT (asset_id, zone_id) WHERE status IN ('OPEN', 'CLAIMED') DO NOTHING
            RETURNING alert_id
            """;

    private static final String UPDATE = """
            UPDATE alert SET status = ?, claimed_by = ?, claimed_at = ?, resolved_by = ?, resolved_at = ?,
                             resolution_note = ?
            WHERE alert_id = ?
            """;

    private static final String PAGE = SELECT + """
            WHERE alert_id > ?
              AND (?::text IS NULL OR status = ?)
              AND (?::text IS NULL OR asset_id = ?)
              AND (?::text IS NULL OR zone_id = ?)
            ORDER BY alert_id LIMIT ?
            """;

    private final JdbcTemplate jdbc;

    public JdbcAlertStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OptionalLong openIfNoneActive(Report trigger, String zoneId) {
        List<Long> ids = jdbc.query(OPEN, (row, index) -> row.getLong(1),
                trigger.assetId(), zoneId, trigger.reportId(), Timestamp.from(trigger.observedAt()));
        return ids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(ids.get(0));
    }

    @Override
    public Optional<Alert> lockById(long alertId) {
        return jdbc.query(SELECT + "WHERE alert_id = ? FOR UPDATE", JdbcAlertStore::mapAlert, alertId)
                .stream().findFirst();
    }

    @Override
    public Optional<Alert> findById(long alertId) {
        return jdbc.query(SELECT + "WHERE alert_id = ?", JdbcAlertStore::mapAlert, alertId).stream().findFirst();
    }

    @Override
    public List<Alert> findByIds(Collection<Long> alertIds) {
        Long[] ids = alertIds.toArray(Long[]::new);
        return jdbc.query(SELECT + "WHERE alert_id = ANY(?::bigint[]) ORDER BY alert_id",
                statement -> statement.setArray(1, statement.getConnection().createArrayOf("bigint", ids)),
                JdbcAlertStore::mapAlert);
    }

    @Override
    public void update(Alert alert) {
        jdbc.update(UPDATE, alert.status().name(), alert.claimedBy(), timestamp(alert.claimedAt()),
                alert.resolvedBy(), timestamp(alert.resolvedAt()), alert.resolutionNote(), alert.alertId());
    }

    @Override
    public List<Alert> findPage(AlertFilter filter, long afterAlertId, int limit) {
        String status = filter.status() == null ? null : filter.status().name();
        return jdbc.query(PAGE, JdbcAlertStore::mapAlert, afterAlertId, status, status,
                filter.assetId(), filter.assetId(), filter.zoneId(), filter.zoneId(), limit);
    }

    @Override
    public Stats.AlertCounts countByStatus() {
        Map<AlertStatus, Long> counts = new EnumMap<>(AlertStatus.class);
        jdbc.query("SELECT status, count(*) FROM alert GROUP BY status",
                row -> { counts.put(AlertStatus.valueOf(row.getString(1)), row.getLong(2)); });
        return new Stats.AlertCounts(counts.getOrDefault(AlertStatus.OPEN, 0L),
                counts.getOrDefault(AlertStatus.CLAIMED, 0L), counts.getOrDefault(AlertStatus.RESOLVED, 0L));
    }

    private static Alert mapAlert(ResultSet row, int index) throws SQLException {
        return new Alert(
                row.getLong("alert_id"), row.getString("asset_id"), row.getString("zone_id"),
                AlertStatus.valueOf(row.getString("status")), instant(row, "opened_at"),
                row.getString("trigger_report_id"), instant(row, "trigger_observed_at"),
                row.getString("claimed_by"), instant(row, "claimed_at"),
                row.getString("resolved_by"), instant(row, "resolved_at"), row.getString("resolution_note"));
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }
}
