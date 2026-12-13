package dev.perimeter.core.entity;

import java.time.Instant;

public record AuditEntry(Instant at, String actor, AuditAction action, AlertStatus fromStatus, AlertStatus toStatus) {

    public static final String SYSTEM_ACTOR = "system";
}
