package com.area.core.usecase;

import com.area.core.entity.AssetPosition;
import com.area.core.entity.BoundingBox;
import com.area.core.entity.DomainException;
import com.area.core.entity.Page;
import com.area.core.entity.ProblemCode;
import com.area.core.entity.TrackPoint;
import com.area.core.port.AssetStore;
import com.area.core.port.ReportStore;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AssetQueryUseCase {

    private final AssetStore assets;
    private final ReportStore reports;
    private final ZoneCatalog zones;

    public AssetQueryUseCase(AssetStore assets, ReportStore reports, ZoneCatalog zones) {
        this.assets = assets;
        this.reports = reports;
        this.zones = zones;
    }

    public Page<AssetPosition> inBox(BoundingBox box, int limit) {
        return assets.findInBox(box, limit);
    }

    public AssetPosition current(String assetId) {
        return assets.findPosition(assetId)
                .orElseThrow(() -> new DomainException(ProblemCode.NOT_FOUND, "No asset " + assetId));
    }

    public List<AssetPosition> currentOf(Collection<String> assetIds) {
        return List.copyOf(assets.findPositions(assetIds).values());
    }

    public Page<TrackPoint> track(String assetId, ReportStore.TrackFilter filter, int limit) {
        current(assetId);
        return reports.findTrack(assetId, filter, limit);
    }

    public Page<AssetPosition> inZone(String zoneId, int limit) {
        zones.find(zoneId).orElseThrow(() -> new DomainException(ProblemCode.NOT_FOUND, "No zone " + zoneId));
        return assets.findInZone(zoneId, limit);
    }
}
