package dev.perimeter.core.entity;

import java.time.Instant;

public record Alert(
        long alertId,
        String assetId,
        String zoneId,
        AlertStatus status,
        Instant openedAt,
        String triggerReportId,
        Instant triggerObservedAt,
        String claimedBy,
        Instant claimedAt,
        String resolvedBy,
        Instant resolvedAt,
        String resolutionNote) {

    public Alert claim(User caller, Instant at) {
        return switch (status) {
            case OPEN -> withState(AlertStatus.CLAIMED, caller.username(), at, null, null, null);
            case CLAIMED -> {
                if (!isOwnedBy(caller)) {
                    throw new DomainException(ProblemCode.ALERT_ALREADY_CLAIMED, "The alert is claimed by " + claimedBy);
                }
                yield this;
            }
            case RESOLVED -> throw new DomainException(ProblemCode.INVALID_STATE, "The alert is already resolved");
        };
    }

    public Alert release(User caller) {
        if (status != AlertStatus.CLAIMED) {
            throw new DomainException(ProblemCode.INVALID_STATE, "Only a claimed alert can be released");
        }
        requireOwnerOrSupervisor(caller);
        return withState(AlertStatus.OPEN, null, null, null, null, null);
    }

    public Alert resolve(User caller, String note, Instant at) {
        return switch (status) {
            case OPEN -> throw new DomainException(ProblemCode.INVALID_STATE, "Claim the alert before resolving it");
            case CLAIMED -> {
                requireOwnerOrSupervisor(caller);
                yield withState(AlertStatus.RESOLVED, claimedBy, claimedAt, caller.username(), at, note);
            }
            case RESOLVED -> {
                if (!caller.username().equals(resolvedBy)) {
                    throw new DomainException(ProblemCode.INVALID_STATE, "The alert was resolved by " + resolvedBy);
                }
                yield this;
            }
        };
    }

    private boolean isOwnedBy(User caller) {
        return caller.username().equals(claimedBy);
    }

    private void requireOwnerOrSupervisor(User caller) {
        if (!isOwnedBy(caller) && !caller.isSupervisor()) {
            throw new DomainException(ProblemCode.NOT_ALERT_OWNER, "The alert is owned by " + claimedBy);
        }
    }

    private Alert withState(AlertStatus next, String owner, Instant ownedAt, String resolver, Instant closedAt, String note) {
        return new Alert(alertId, assetId, zoneId, next, openedAt, triggerReportId, triggerObservedAt,
                owner, ownedAt, resolver, closedAt, note);
    }
}
