package dev.perimeter.core.entity;

public enum ProblemCode {
    VALIDATION_FAILED(400, "Validation failed"),
    UNAUTHENTICATED(401, "Authentication required"),
    FORBIDDEN(403, "Forbidden"),
    NOT_ALERT_OWNER(403, "Not the owner of this alert"),
    NOT_FOUND(404, "Not found"),
    ALERT_ALREADY_CLAIMED(409, "Alert already claimed"),
    INVALID_STATE(409, "Invalid alert state"),
    PAYLOAD_TOO_LARGE(413, "Payload too large"),
    UNSUPPORTED_MEDIA_TYPE(415, "Unsupported media type"),
    INTERNAL_ERROR(500, "Internal error");

    private final int status;
    private final String title;

    ProblemCode(int status, String title) {
        this.status = status;
        this.title = title;
    }

    public int status() {
        return status;
    }

    public String title() {
        return title;
    }
}
