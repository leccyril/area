package dev.perimeter.core.usecase;

import dev.perimeter.core.entity.Alert;
import dev.perimeter.core.entity.AuditEntry;
import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.port.AlertStore;
import dev.perimeter.core.port.AuditStore;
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
