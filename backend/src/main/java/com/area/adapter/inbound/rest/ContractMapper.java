package com.area.adapter.inbound.rest;

import com.area.adapter.inbound.rest.contract.AlertCountsDto;
import com.area.adapter.inbound.rest.contract.AlertDto;
import com.area.adapter.inbound.rest.contract.AlertStatusDto;
import com.area.adapter.inbound.rest.contract.AssetPositionDto;
import com.area.adapter.inbound.rest.contract.AuditEntryDto;
import com.area.adapter.inbound.rest.contract.BatchRejectionDto;
import com.area.adapter.inbound.rest.contract.BatchResultDto;
import com.area.adapter.inbound.rest.contract.SourceTypeDto;
import com.area.adapter.inbound.rest.contract.StatsDto;
import com.area.adapter.inbound.rest.contract.TrackPointDto;
import com.area.core.entity.Alert;
import com.area.core.entity.AssetPosition;
import com.area.core.entity.AuditEntry;
import com.area.core.entity.BatchResult;
import com.area.core.entity.ParsedLine;
import com.area.core.entity.Stats;
import com.area.core.entity.TrackPoint;

public final class ContractMapper {

    private ContractMapper() {
    }

    public static AlertDto alert(Alert alert) {
        return new AlertDto(String.valueOf(alert.alertId()), alert.assetId(), alert.zoneId(),
                AlertStatusDto.fromValue(alert.status().name()), ApiTime.format(alert.openedAt()),
                alert.triggerReportId())
                .triggerObservedAt(ApiTime.format(alert.triggerObservedAt()))
                .claimedBy(alert.claimedBy())
                .claimedAt(ApiTime.format(alert.claimedAt()))
                .resolvedBy(alert.resolvedBy())
                .resolvedAt(ApiTime.format(alert.resolvedAt()))
                .resolutionNote(alert.resolutionNote());
    }

    public static AuditEntryDto auditEntry(AuditEntry entry) {
        return new AuditEntryDto(ApiTime.format(entry.at()), entry.actor(),
                AuditEntryDto.ActionEnum.fromValue(entry.action().name()),
                AlertStatusDto.fromValue(entry.toStatus().name()))
                .fromStatus(entry.fromStatus() == null ? null : entry.fromStatus().name());
    }

    public static AssetPositionDto assetPosition(AssetPosition position) {
        return new AssetPositionDto(position.assetId(), position.reportId(), ApiTime.format(position.observedAt()),
                position.lat(), position.lon())
                .kind(position.kind())
                .speedKn(position.speedKn())
                .headingDeg(position.headingDeg())
                .source(position.source());
    }

    public static TrackPointDto trackPoint(TrackPoint point) {
        return new TrackPointDto(point.reportId(), ApiTime.format(point.observedAt()), point.lat(), point.lon(),
                SourceTypeDto.fromValue(point.sourceType().name()))
                .source(point.source());
    }

    public static BatchResultDto batchResult(BatchResult result) {
        return new BatchResultDto((long) result.received(), (long) result.accepted(), (long) result.duplicates(),
                (long) result.rejected(), result.rejections().stream().map(ContractMapper::rejection).toList());
    }

    public static StatsDto stats(Stats stats) {
        Stats.AlertCounts alerts = stats.alerts();
        return new StatsDto(stats.received(), stats.accepted(), stats.duplicates(), stats.rejected(), stats.assets(),
                new AlertCountsDto(alerts.open(), alerts.claimed(), alerts.resolved()));
    }

    private static BatchRejectionDto rejection(ParsedLine.Rejected line) {
        return new BatchRejectionDto((long) line.line(), BatchRejectionDto.CodeEnum.fromValue(line.code().name()))
                .detail(line.detail());
    }
}
