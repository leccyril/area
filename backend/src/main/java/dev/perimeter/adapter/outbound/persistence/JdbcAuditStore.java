package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.entity.AlertStatus;
import dev.perimeter.core.entity.AuditAction;
import dev.perimeter.core.entity.AuditEntry;
import dev.perimeter.core.port.AuditStore;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcAuditStore implements AuditStore {

    private final JdbcTemplate jdbc;

    public JdbcAuditStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(long alertId, AuditEntry entry) {
        jdbc.update("INSERT INTO alert_audit (alert_id, at, actor, action, from_status, to_status) VALUES (?, ?, ?, ?, ?, ?)",
                alertId, Timestamp.from(entry.at()), entry.actor(), entry.action().name(),
                entry.fromStatus() == null ? null : entry.fromStatus().name(), entry.toStatus().name());
    }

    @Override
    public List<AuditEntry> findByAlert(long alertId) {
        return jdbc.query(
                "SELECT at, actor, action, from_status, to_status FROM alert_audit WHERE alert_id = ? ORDER BY audit_id",
                (row, index) -> new AuditEntry(
                        row.getTimestamp("at").toInstant(), row.getString("actor"),
                        AuditAction.valueOf(row.getString("action")),
                        row.getString("from_status") == null ? null : AlertStatus.valueOf(row.getString("from_status")),
                        AlertStatus.valueOf(row.getString("to_status"))),
                alertId);
    }
}
