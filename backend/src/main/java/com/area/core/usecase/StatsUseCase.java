package com.area.core.usecase;

import com.area.core.entity.RejectedLine;
import com.area.core.entity.Stats;
import com.area.core.port.AlertStore;
import com.area.core.port.AssetStore;
import com.area.core.port.IngestCounterStore;
import com.area.core.port.RejectionStore;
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
