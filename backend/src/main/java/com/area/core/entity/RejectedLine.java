package com.area.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
public class RejectedLine {

    @Id
    @Column(name = "rejected_id")
    private Long id;

    private Instant receivedAt;

    private String requestId;

    @Column(name = "line_no")
    private int line;

    @Enumerated(EnumType.STRING)
    private RejectionCode code;

    private String detail;

    private String raw;

    private int rawLength;

    protected RejectedLine() {
    }

    public long id() {
        return id;
    }

    public Instant receivedAt() {
        return receivedAt;
    }

    public String requestId() {
        return requestId;
    }

    public int line() {
        return line;
    }

    public RejectionCode code() {
        return code;
    }

    public String detail() {
        return detail;
    }

    public String raw() {
        return raw;
    }

    public int rawLength() {
        return rawLength;
    }
}
