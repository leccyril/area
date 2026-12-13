package dev.perimeter.core.port;

import dev.perimeter.core.entity.AuditEntry;
import java.util.List;

public interface AuditStore {

    void append(long alertId, AuditEntry entry);

    List<AuditEntry> findByAlert(long alertId);
}
