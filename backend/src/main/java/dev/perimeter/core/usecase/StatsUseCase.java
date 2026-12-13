package dev.perimeter.core.usecase;

import dev.perimeter.core.entity.RejectedLine;
import dev.perimeter.core.entity.Stats;
import dev.perimeter.core.port.AlertStore;
import dev.perimeter.core.port.AssetStore;
import dev.perimeter.core.port.IngestCounterStore;
import dev.perimeter.core.port.RejectionStore;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StatsUseCase {

    private final IngestCounterStore counters;
    private final AssetStore assets;
    private final AlertStore alerts;
    private final RejectionStore rejections;

    public StatsUseCase(IngestCounterStore counters, AssetStore assets, AlertStore alerts, RejectionStore rejections) {
        this.counters = counters;
        this.assets = assets;
        this.alerts = alerts;
        this.rejections = rejections;
    }

    public Stats stats() {
        IngestCounterStore.Totals totals = counters.totals();
        return new Stats(totals.received(), totals.accepted(), totals.duplicates(), totals.rejected(),
                assets.count(), alerts.countByStatus());
    }

    public List<RejectedLine> rejections(long beforeId, int limit) {
        return rejections.findPage(beforeId, limit);
    }
}
