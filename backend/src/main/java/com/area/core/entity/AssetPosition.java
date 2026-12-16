package com.area.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

// Read-only on purpose: the current position is written by one guarded upsert, never by a flush.
@Entity
@Immutable
public class AssetPosition {

    @Id
    @Column(name = "asset_id")
    private String id;

    private String kind;

    private String reportId;

    private Instant observedAt;

    private double lat;

    private double lon;

    private Double speedKn;

    private Double headingDeg;

    private String source;

    @JdbcTypeCode(SqlTypes.ARRAY)
    private String[] insideZones;

    protected AssetPosition() {
    }

    public static AssetPosition of(Report report, Set<String> insideZones) {
        var position = new AssetPosition();
        position.id = report.assetId();
        position.kind = report.kind();
        position.reportId = report.reportId();
        position.observedAt = report.observedAt();
        position.lat = report.lat();
        position.lon = report.lon();
        position.speedKn = report.speedKn();
        position.headingDeg = report.headingDeg();
        position.source = report.source();
        position.insideZones = insideZones.toArray(String[]::new);
        return position;
    }

    public String assetId() {
        return id;
    }

    public String kind() {
        return kind;
    }

    public String reportId() {
        return reportId;
    }

    public Instant observedAt() {
        return observedAt;
    }

    public double lat() {
        return lat;
    }

    public double lon() {
        return lon;
    }

    public Double speedKn() {
        return speedKn;
    }

    public Double headingDeg() {
        return headingDeg;
    }

    public String source() {
        return source;
    }

    public Set<String> insideZones() {
        return new TreeSet<>(List.of(insideZones));
    }
}
