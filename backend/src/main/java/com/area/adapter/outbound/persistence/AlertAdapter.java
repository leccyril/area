package com.area.adapter.outbound.persistence;

import com.area.core.entity.Alert;
import com.area.core.entity.AlertStatus;
import com.area.core.entity.Alert_;
import com.area.core.entity.Report;
import com.area.core.entity.Stats;
import com.area.core.port.AlertStore;
import jakarta.persistence.metamodel.SingularAttribute;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class AlertAdapter implements AlertStore {

    private final AlertRepository repository;

    public AlertAdapter(AlertRepository repository) {
        this.repository = repository;
    }

    @Override
    public OptionalLong openIfNoneActive(Report trigger, String zoneId) {
        List<Long> ids = repository.openIfNoneActive(
                trigger.assetId(), zoneId, trigger.reportId(), trigger.observedAt());
        return ids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(ids.get(0));
    }

    @Override
    public Optional<Alert> lockById(long alertId) {
        return repository.lockById(alertId);
    }

    @Override
    public Optional<Alert> findById(long alertId) {
        return repository.findById(alertId);
    }

    @Override
    public List<Alert> findByIds(Collection<Long> alertIds) {
        return alertIds.isEmpty() ? List.of() : repository.findByIdInOrderById(alertIds);
    }

    @Override
    public void update(Alert alert) {
        repository.saveAndFlush(alert);
    }

    @Override
    public List<Alert> findPage(AlertFilter filter, long afterAlertId, int limit) {
        Specification<Alert> page = after(afterAlertId)
                .and(equalIfPresent(Alert_.status, filter.status()))
                .and(equalIfPresent(Alert_.assetId, filter.assetId()))
                .and(equalIfPresent(Alert_.zoneId, filter.zoneId()));
        return repository.findBy(page, query -> query.sortBy(Sort.by(Alert_.ID)).limit(limit).all());
    }

    @Override
    public Stats.AlertCounts countByStatus() {
        Map<AlertStatus, Long> counts = new EnumMap<>(AlertStatus.class);
        repository.countByStatus().forEach(row -> counts.put((AlertStatus) row[0], (Long) row[1]));
        return new Stats.AlertCounts(counts.getOrDefault(AlertStatus.OPEN, 0L),
                counts.getOrDefault(AlertStatus.CLAIMED, 0L), counts.getOrDefault(AlertStatus.RESOLVED, 0L));
    }

    private static Specification<Alert> after(long alertId) {
        return (alert, query, builder) -> builder.gt(alert.get(Alert_.id), alertId);
    }

    private static <T> Specification<Alert> equalIfPresent(SingularAttribute<Alert, T> attribute, T value) {
        return (alert, query, builder) -> value == null ? null : builder.equal(alert.get(attribute), value);
    }
}
