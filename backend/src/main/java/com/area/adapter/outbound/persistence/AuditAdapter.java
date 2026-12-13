package com.area.adapter.outbound.persistence;

import com.area.core.entity.AuditEntry;
import com.area.core.port.AuditStore;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class AuditAdapter implements AuditStore {

    private final AuditRepository repository;

    public AuditAdapter(AuditRepository repository) {
        this.repository = repository;
    }

    @Override
    public void append(long alertId, AuditEntry entry) {
        repository.save(entry.forAlert(alertId));
    }

    @Override
    public List<AuditEntry> findByAlert(long alertId) {
        return repository.findByAlertIdOrderById(alertId);
    }
}
