package dev.perimeter.core.usecase;

import dev.perimeter.core.entity.AssetPosition;
import dev.perimeter.core.entity.BoundingBox;
import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.Page;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.entity.TrackPoint;
import dev.perimeter.core.port.AssetStore;
import dev.perimeter.core.port.ReportStore;
import java.time.Instant;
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

    public Page<TrackPoint> track(String assetId, Instant from, Instant to, int limit) {
        current(assetId);
        return reports.findTrack(assetId, from, to, limit);
    }

    public Page<AssetPosition> inZone(String zoneId, int limit) {
        zones.find(zoneId).orElseThrow(() -> new DomainException(ProblemCode.NOT_FOUND, "No zone " + zoneId));
        return assets.findInZone(zoneId, limit);
    }
}
