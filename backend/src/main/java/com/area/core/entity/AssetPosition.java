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
    private String id;

    @Column(name = "kind")
    private String kind;

    @Column(name = "report_id")
    private String reportId;

    @Column(name = "observed_at")
    private Instant observedAt;

    @Column(name = "lat")
    private double lat;

    @Column(name = "lon")
    private double lon;

    @Column(name = "speed_kn")
    private Double speedKn;

    @Column(name = "heading_deg")
    private Double headingDeg;

    @Column(name = "source")
    private String source;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "inside_zones")
    private String[] insideZones;

    protected AssetPosition() {
    }

    public static AssetPosition of(Report report, Set<String> insideZones) {
        AssetPosition position = new AssetPosition();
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
