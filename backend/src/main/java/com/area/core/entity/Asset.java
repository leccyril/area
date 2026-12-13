package com.area.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
public class Asset {

    @Id
    private String id;

    @Column(name = "first_seen_at", insertable = false, updatable = false)
    private Instant firstSeenAt;

    protected Asset() {
    }

    public String assetId() {
        return id;
    }

    public Instant firstSeenAt() {
        return firstSeenAt;
    }
}
