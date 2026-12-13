package com.area.core.port;

import com.area.core.entity.Alert;
import com.area.core.entity.AlertStatus;
import com.area.core.entity.Report;
import com.area.core.entity.Stats;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

public interface AlertStore {

    OptionalLong openIfNoneActive(Report trigger, String zoneId);

    Optional<Alert> lockById(long alertId);

    Optional<Alert> findById(long alertId);

    List<Alert> findByIds(Collection<Long> alertIds);

    void update(Alert alert);

    List<Alert> findPage(AlertFilter filter, long afterAlertId, int limit);

    Stats.AlertCounts countByStatus();

    record AlertFilter(AlertStatus status, String assetId, String zoneId) {
    }
}
