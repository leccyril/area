package com.area.core.port;

import com.area.core.entity.AuditEntry;
import java.util.List;

public interface AuditStore {

    void append(long alertId, AuditEntry entry);

    List<AuditEntry> findByAlert(long alertId);
}
