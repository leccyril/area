package com.area.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "alert_audit")
public class AuditEntry {

    public static final String SYSTEM_ACTOR = "system";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long id;

    @Column(nullable = false)
    private Long alertId;

    @Column(nullable = false)
    private Instant at;

    @Column(nullable = false)
    private String actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    private AlertStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AlertStatus toStatus;

    protected AuditEntry() {
    }

    public AuditEntry(Instant at, String actor, AuditAction action, AlertStatus fromStatus, AlertStatus toStatus) {
        this.at = at;
        this.actor = actor;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
    }

    public AuditEntry forAlert(long ownerAlertId) {
        var entry = new AuditEntry(at, actor, action, fromStatus, toStatus);
        entry.alertId = ownerAlertId;
        return entry;
    }

    public Instant at() {
        return at;
    }

    public String actor() {
        return actor;
    }

    public AuditAction action() {
        return action;
    }

    public AlertStatus fromStatus() {
        return fromStatus;
    }

    public AlertStatus toStatus() {
        return toStatus;
    }
}
