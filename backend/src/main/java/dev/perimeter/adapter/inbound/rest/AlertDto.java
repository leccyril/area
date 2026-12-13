package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.Alert;

public record AlertDto(String alertId, String assetId, String zoneId, String status, String openedAt,
        String triggerReportId, String triggerObservedAt, String claimedBy, String claimedAt, String resolvedBy,
        String resolvedAt, String resolutionNote) {

    public static AlertDto of(Alert alert) {
        return new AlertDto(String.valueOf(alert.alertId()), alert.assetId(), alert.zoneId(), alert.status().name(),
                ApiTime.format(alert.openedAt()), alert.triggerReportId(), ApiTime.format(alert.triggerObservedAt()),
                alert.claimedBy(), ApiTime.format(alert.claimedAt()), alert.resolvedBy(),
                ApiTime.format(alert.resolvedAt()), alert.resolutionNote());
    }
}
