package com.area.core.usecase;

import com.area.core.entity.Alert;
import com.area.core.entity.AuditAction;
import com.area.core.entity.AuditEntry;
import com.area.core.entity.DomainException;
import com.area.core.entity.ErrorCode;
import com.area.core.entity.User;
import com.area.core.port.AlertStore;
import com.area.core.port.AuditStore;
import com.area.core.port.ChangePublisher;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertCommandUseCase {

    private static final int MAX_NOTE_LENGTH = 500;

    private final AlertStore alerts;
    private final AuditStore audit;
    private final ChangePublisher publisher;
    private final Clock clock;

    public AlertCommandUseCase(AlertStore alerts, AuditStore audit, ChangePublisher publisher, Clock clock) {
        this.alerts = alerts;
        this.audit = audit;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Transactional
    public Alert claim(long alertId, User caller) {
        Instant now = now();
        return transition(alertId, caller, AuditAction.CLAIMED, now, alert -> alert.claim(caller, now));
    }

    @Transactional
    public Alert release(long alertId, User caller) {
        return transition(alertId, caller, AuditAction.RELEASED, now(), alert -> alert.release(caller));
    }

    @Transactional
    public Alert resolve(long alertId, User caller, String note) {
        requireValidNote(note);
        Instant now = now();
        return transition(alertId, caller, AuditAction.RESOLVED, now, alert -> alert.resolve(caller, note, now));
    }

    private Alert transition(long alertId, User caller, AuditAction action, Instant at, Function<Alert, Alert> command) {
        Alert before = alerts.lockById(alertId)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "No alert " + alertId));
        Alert after = command.apply(before);
        if (after == before) {
            return before;
        }
        // Built before the update: the store writes the new state into the locked instance, which is `before`.
        AuditEntry entry = new AuditEntry(at, caller.username(), action, before.status(), after.status());
        alerts.update(after);
        audit.append(alertId, entry);
        publisher.alertsChanged(List.of(alertId));
        return after;
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MILLIS);
    }

    private static void requireValidNote(String note) {
        boolean valid = note != null && !note.isBlank() && note.codePointCount(0, note.length()) <= MAX_NOTE_LENGTH;
        if (!valid) {
            throw new DomainException(ErrorCode.VALIDATION_FAILED, "note must have 1 to 500 characters");
        }
    }
}
