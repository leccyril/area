package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.AlertStatus;
import dev.perimeter.core.entity.AuditEntry;
import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.port.AlertStore;
import dev.perimeter.core.usecase.AlertCommandUseCase;
import dev.perimeter.core.usecase.AlertQueryUseCase;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

    private static final int DEFAULT_ALERTS = 100;
    private static final int MAX_ALERTS = 500;
    private static final String CURSOR_PREFIX = "after:";

    private final AlertQueryUseCase queries;
    private final AlertCommandUseCase commands;

    public AlertController(AlertQueryUseCase queries, AlertCommandUseCase commands) {
        this.queries = queries;
        this.commands = commands;
    }

    @GetMapping
    public AlertPageDto list(@RequestParam(required = false) String status,
            @RequestParam(required = false) String assetId, @RequestParam(required = false) String zoneId,
            @RequestParam(required = false) String limit, @RequestParam(required = false) String cursor) {
        AlertStore.AlertFilter filter = new AlertStore.AlertFilter(parseStatus(status), assetId, zoneId);
        AlertQueryUseCase.AlertPage page =
                queries.list(filter, decodeCursor(cursor), Limits.resolve(limit, DEFAULT_ALERTS, MAX_ALERTS));
        String next = page.nextAfterAlertId() == null ? null : encodeCursor(page.nextAfterAlertId());
        return new AlertPageDto(page.items().stream().map(AlertDto::of).toList(), next);
    }

    @GetMapping("/{alertId}")
    public AlertDto get(@PathVariable String alertId) {
        return AlertDto.of(queries.get(parseId(alertId)));
    }

    @GetMapping("/{alertId}/audit")
    public AuditPageDto audit(@PathVariable String alertId) {
        return new AuditPageDto(queries.auditTrail(parseId(alertId)).stream().map(AuditEntryDto::of).toList());
    }

    @PostMapping("/{alertId}/claim")
    public AlertDto claim(@PathVariable String alertId, @AuthenticationPrincipal Jwt jwt) {
        return AlertDto.of(commands.claim(parseId(alertId), CurrentUser.of(jwt)));
    }

    @PostMapping("/{alertId}/release")
    public AlertDto release(@PathVariable String alertId, @AuthenticationPrincipal Jwt jwt) {
        return AlertDto.of(commands.release(parseId(alertId), CurrentUser.of(jwt)));
    }

    @PostMapping("/{alertId}/resolve")
    public AlertDto resolve(@PathVariable String alertId, @AuthenticationPrincipal Jwt jwt,
            @RequestBody(required = false) ResolveRequest request) {
        String note = request == null ? null : request.note();
        return AlertDto.of(commands.resolve(parseId(alertId), CurrentUser.of(jwt), note));
    }

    private static long parseId(String alertId) {
        try {
            return Long.parseLong(alertId);
        } catch (NumberFormatException e) {
            throw new DomainException(ProblemCode.NOT_FOUND, "No alert " + alertId);
        }
    }

    private static AlertStatus parseStatus(String status) {
        if (status == null) {
            return null;
        }
        try {
            return AlertStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new DomainException(ProblemCode.VALIDATION_FAILED, "status must be OPEN, CLAIMED or RESOLVED");
        }
    }

    private static String encodeCursor(long afterAlertId) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString((CURSOR_PREFIX + afterAlertId).getBytes(StandardCharsets.UTF_8));
    }

    private static long decodeCursor(String cursor) {
        if (cursor == null) {
            return 0;
        }
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            if (decoded.startsWith(CURSOR_PREFIX)) {
                return Long.parseLong(decoded.substring(CURSOR_PREFIX.length()));
            }
        } catch (IllegalArgumentException e) {
            throw invalidCursor();
        }
        throw invalidCursor();
    }

    private static DomainException invalidCursor() {
        return new DomainException(ProblemCode.VALIDATION_FAILED, "cursor is not a nextCursor of this endpoint");
    }

    public record ResolveRequest(String note) {
    }

    public record AlertPageDto(List<AlertDto> items, String nextCursor) {
    }

    public record AuditPageDto(List<AuditEntryDto> items) {
    }

    public record AuditEntryDto(String at, String actor, String action, String fromStatus, String toStatus) {

        static AuditEntryDto of(AuditEntry entry) {
            return new AuditEntryDto(ApiTime.format(entry.at()), entry.actor(), entry.action().name(),
                    entry.fromStatus() == null ? null : entry.fromStatus().name(), entry.toStatus().name());
        }
    }
}
