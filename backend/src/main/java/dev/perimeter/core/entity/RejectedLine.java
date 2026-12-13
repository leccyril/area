package dev.perimeter.core.entity;

import java.time.Instant;

public record RejectedLine(
        long id, Instant receivedAt, String requestId, int line, RejectionCode code, String detail, String raw, int rawLength) {
}
