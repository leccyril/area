package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.AssetPosition;

public record AssetPositionDto(String assetId, String kind, String reportId, String observedAt, double lat, double lon,
        Double speedKn, Double headingDeg, String source) {

    public static AssetPositionDto of(AssetPosition position) {
        return new AssetPositionDto(position.assetId(), position.kind(), position.reportId(),
                ApiTime.format(position.observedAt()), position.lat(), position.lon(), position.speedKn(),
                position.headingDeg(), position.source());
    }
}
