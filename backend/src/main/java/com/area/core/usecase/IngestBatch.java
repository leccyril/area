package com.area.core.usecase;

import com.area.core.entity.AlertStatus;
import com.area.core.entity.AssetPosition;
import com.area.core.entity.AuditAction;
import com.area.core.entity.AuditEntry;
import com.area.core.entity.BatchResult;
import com.area.core.entity.InstanceIdentity;
import com.area.core.entity.ParsedLine;
import com.area.core.entity.Report;
import com.area.core.port.AlertStore;
import com.area.core.port.AssetStore;
import com.area.core.port.AuditStore;
import com.area.core.port.ChangePublisher;
import com.area.core.port.IngestCounterStore;
import com.area.core.port.RejectionStore;
import com.area.core.port.ReportStore;
import com.area.core.service.ZoneCatalog;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.transaction.support.TransactionTemplate;

public class IngestBatch {

    private static final int MAX_ATTEMPTS = 4;

    private final ReportStore reports;
    private final AssetStore assets;
    private final AlertStore alerts;
    private final AuditStore audit;
    private final RejectionStore rejections;
    private final IngestCounterStore counters;
    private final ChangePublisher publisher;
    private final ZoneCatalog zones;
    private final TransactionTemplate transaction;
    private final InstanceIdentity instance;
    private final Clock clock;

    public IngestBatch(ReportStore reports, AssetStore assets, AlertStore alerts, AuditStore audit,
            RejectionStore rejections, IngestCounterStore counters, ChangePublisher publisher, ZoneCatalog zones,
            TransactionTemplate transaction, InstanceIdentity instance, Clock clock) {
        this.reports = reports;
        this.assets = assets;
        this.alerts = alerts;
        this.audit = audit;
        this.rejections = rejections;
        this.counters = counters;
        this.publisher = publisher;
        this.zones = zones;
        this.transaction = transaction;
        this.instance = instance;
        this.clock = clock;
    }

    public BatchResult ingest(List<ParsedLine> lines, String requestId) {
        for (var attempt = 1; ; attempt++) {
            try {
                return transaction.execute(status -> ingestInTransaction(lines, requestId));
            } catch (PessimisticLockingFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
            }
        }
    }

    private BatchResult ingestInTransaction(List<ParsedLine> lines, String requestId) {
        var valid = lines.stream()
                .filter(ParsedLine.Valid.class::isInstance)
                .map(line -> ((ParsedLine.Valid) line).report())
                .toList();
        var rejected = lines.stream()
                .filter(ParsedLine.Rejected.class::isInstance)
                .map(ParsedLine.Rejected.class::cast)
                .toList();
        var accepted = storeNewReports(valid);
        applyToCurrentPositions(accepted);
        rejections.save(requestId, rejected);
        var duplicates = valid.size() - accepted.size();
        counters.add(instance.id(), lines.size(), accepted.size(), duplicates, rejected.size());
        return new BatchResult(lines.size(), accepted.size(), duplicates, rejected.size(), rejected);
    }

    private List<Report> storeNewReports(List<Report> valid) {
        var firstPerId = new LinkedHashMap<String, Report>();
        valid.forEach(report -> firstPerId.putIfAbsent(report.reportId(), report));
        var ordered = firstPerId.values().stream().sorted(Comparator.comparing(Report::reportId)).toList();
        var stored = reports.insertNew(ordered);
        return firstPerId.values().stream().filter(report -> stored.contains(report.reportId())).toList();
    }

    private void applyToCurrentPositions(List<Report> accepted) {
        if (accepted.isEmpty()) {
            return;
        }
        var byAsset = new TreeMap<String, List<Report>>();
        accepted.forEach(report -> byAsset.computeIfAbsent(report.assetId(), id -> new ArrayList<>()).add(report));
        assets.registerAndLock(List.copyOf(byAsset.keySet()));
        var current = assets.findPositions(byAsset.keySet());
        var moved = new ArrayList<AssetPosition>();
        var openedAlerts = new ArrayList<Long>();
        byAsset.forEach((assetId, assetReports) -> {
            var before = current.get(assetId);
            var after = advance(before, assetReports, openedAlerts);
            if (after != before) {
                moved.add(after);
            }
        });
        assets.savePositions(moved);
        publisher.positionsChanged(moved.stream().map(AssetPosition::assetId).toList());
        publisher.alertsChanged(openedAlerts);
    }

    private AssetPosition advance(AssetPosition start, List<Report> reportsInDeliveryOrder, List<Long> openedAlerts) {
        var position = start;
        for (var report : reportsInDeliveryOrder) {
            var late = position != null && !report.supersedes(position.observedAt(), position.reportId());
            if (late) {
                continue;
            }
            var inside = zones.zonesContaining(report.lat(), report.lon());
            var insideBefore = position == null ? Set.<String>of() : position.insideZones();
            inside.stream()
                    .filter(zoneId -> !insideBefore.contains(zoneId) && zones.raisesAlerts(zoneId))
                    .forEach(zoneId -> openAlert(report, zoneId, openedAlerts));
            position = AssetPosition.of(report, inside);
        }
        return position;
    }

    private void openAlert(Report trigger, String zoneId, List<Long> openedAlerts) {
        alerts.openIfNoneActive(trigger, zoneId).ifPresent(alertId -> {
            audit.append(alertId, new AuditEntry(
                    clock.instant(), AuditEntry.SYSTEM_ACTOR, AuditAction.OPENED, null, AlertStatus.OPEN));
            openedAlerts.add(alertId);
        });
    }
}
