package dev.perimeter.core.entity;

import java.time.Instant;
import java.util.Set;

public record AssetPosition(
        String assetId,
        String kind,
        String reportId,
        Instant observedAt,
        double lat,
        double lon,
        Double speedKn,
        Double headingDeg,
        String source,
        Set<String> insideZones) {

    public static AssetPosition of(Report report, Set<String> insideZones) {
        return new AssetPosition(report.assetId(), report.kind(), report.reportId(), report.observedAt(),
                report.lat(), report.lon(), report.speedKn(), report.headingDeg(), report.source(), insideZones);
    }
}
