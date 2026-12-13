package com.area.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

// A command never changes the instance it is called on: it returns a new one, or the same one when nothing
// changes. The use case relies on that to skip the write and the audit entry of a repeated command.
@Entity
public class Alert {

    public static final String ALERT_ID = "id";
    public static final String ASSET_ID = "assetId";
    public static final String ZONE_ID = "zoneId";
    public static final String STATUS = "status";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id", nullable = false, updatable = false)
    private String assetId;

    @Column(name = "zone_id", nullable = false, updatable = false)
    private String zoneId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private AlertStatus status;

    @Column(name = "opened_at", insertable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "trigger_report_id", nullable = false, updatable = false)
    private String triggerReportId;

    @Column(name = "trigger_observed_at", nullable = false, updatable = false)
    private Instant triggerObservedAt;

    @Column(name = "claimed_by")
    private String claimedBy;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    @Column(name = "resolved_by")
    private String resolvedBy;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "resolution_note")
    private String resolutionNote;

    protected Alert() {
    }

    private Alert(Alert source) {
        id = source.id;
        assetId = source.assetId;
        zoneId = source.zoneId;
        status = source.status;
        openedAt = source.openedAt;
        triggerReportId = source.triggerReportId;
        triggerObservedAt = source.triggerObservedAt;
        claimedBy = source.claimedBy;
        claimedAt = source.claimedAt;
        resolvedBy = source.resolvedBy;
        resolvedAt = source.resolvedAt;
        resolutionNote = source.resolutionNote;
    }

    public Alert claim(User caller, Instant at) {
        return switch (status) {
            case OPEN -> claimedCopy(caller.username(), at);
            case CLAIMED -> {
                if (!isOwnedBy(caller)) {
                    throw new DomainException(ErrorCode.ALERT_ALREADY_CLAIMED, "The alert is claimed by " + claimedBy);
                }
                yield this;
            }
            case RESOLVED -> throw new DomainException(ErrorCode.INVALID_STATE, "The alert is already resolved");
        };
    }

    public Alert release(User caller) {
        if (status != AlertStatus.CLAIMED) {
            throw new DomainException(ErrorCode.INVALID_STATE, "Only a claimed alert can be released");
        }
        requireOwnerOrSupervisor(caller);
        Alert released = new Alert(this);
        released.status = AlertStatus.OPEN;
        released.claimedBy = null;
        released.claimedAt = null;
        return released;
    }

    public Alert resolve(User caller, String note, Instant at) {
        return switch (status) {
            case OPEN -> throw new DomainException(ErrorCode.INVALID_STATE, "Claim the alert before resolving it");
            case CLAIMED -> {
                requireOwnerOrSupervisor(caller);
                yield resolvedCopy(caller.username(), at, note);
            }
            case RESOLVED -> {
                if (!caller.username().equals(resolvedBy)) {
                    throw new DomainException(ErrorCode.INVALID_STATE, "The alert was resolved by " + resolvedBy);
                }
                yield this;
            }
        };
    }

    public long alertId() {
        return id;
    }

    public String assetId() {
        return assetId;
    }

    public String zoneId() {
        return zoneId;
    }

    public AlertStatus status() {
        return status;
    }

    public Instant openedAt() {
        return openedAt;
    }

    public String triggerReportId() {
        return triggerReportId;
    }

    public Instant triggerObservedAt() {
        return triggerObservedAt;
    }

    public String claimedBy() {
        return claimedBy;
    }

    public Instant claimedAt() {
        return claimedAt;
    }

    public String resolvedBy() {
        return resolvedBy;
    }

    public Instant resolvedAt() {
        return resolvedAt;
    }

    public String resolutionNote() {
        return resolutionNote;
    }

    private Alert claimedCopy(String owner, Instant at) {
        Alert claimed = new Alert(this);
        claimed.status = AlertStatus.CLAIMED;
        claimed.claimedBy = owner;
        claimed.claimedAt = at;
        return claimed;
    }

    private Alert resolvedCopy(String resolver, Instant at, String note) {
        Alert resolved = new Alert(this);
        resolved.status = AlertStatus.RESOLVED;
        resolved.resolvedBy = resolver;
        resolved.resolvedAt = at;
        resolved.resolutionNote = note;
        return resolved;
    }

    private boolean isOwnedBy(User caller) {
        return caller.username().equals(claimedBy);
    }

    private void requireOwnerOrSupervisor(User caller) {
        if (!isOwnedBy(caller) && !caller.isSupervisor()) {
            throw new DomainException(ErrorCode.NOT_ALERT_OWNER, "The alert is owned by " + claimedBy);
        }
    }
}
