package com.area.core.usecase;

import com.area.core.entity.Alert;
import com.area.core.entity.AuditEntry;
import com.area.core.entity.DomainException;
import com.area.core.entity.ProblemCode;
import com.area.core.port.AlertStore;
import com.area.core.port.AuditStore;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AlertQueryUseCase {

    private final AlertStore alerts;
    private final AuditStore audit;

    public AlertQueryUseCase(AlertStore alerts, AuditStore audit) {
        this.alerts = alerts;
        this.audit = audit;
    }

    public AlertPage list(AlertStore.AlertFilter filter, long afterAlertId, int limit) {
        List<Alert> rows = alerts.findPage(filter, afterAlertId, limit + 1);
        boolean hasMore = rows.size() > limit;
        List<Alert> items = hasMore ? rows.subList(0, limit) : rows;
        Long next = hasMore ? items.get(items.size() - 1).alertId() : null;
        return new AlertPage(List.copyOf(items), next);
    }

    public Alert get(long alertId) {
        return alerts.findById(alertId)
                .orElseThrow(() -> new DomainException(ProblemCode.NOT_FOUND, "No alert " + alertId));
    }

    public List<Alert> getAll(List<Long> alertIds) {
        return alerts.findByIds(alertIds);
    }

    public List<AuditEntry> auditTrail(long alertId) {
        get(alertId);
        return audit.findByAlert(alertId);
    }

    public record AlertPage(List<Alert> items, Long nextAfterAlertId) {
    }
}
