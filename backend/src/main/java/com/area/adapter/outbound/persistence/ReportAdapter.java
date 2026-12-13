package com.area.adapter.outbound.persistence;

import com.area.core.entity.Page;
import com.area.core.entity.Report;
import com.area.core.entity.SourceType;
import com.area.core.entity.TrackPoint;
import com.area.core.port.ReportStore;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.hibernate.query.NativeQuery;
import org.hibernate.type.StandardBasicTypes;
import org.springframework.stereotype.Repository;

// Native on both sides: the insert is the exactly-once decision for a whole batch, and the read must work
// while source_type is still being backfilled.
@Repository
public class ReportAdapter implements ReportStore {

    private static final String INSERT_NEW = """
            INSERT INTO report (id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source,
                                source_type)
            SELECT report_id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source,
                   report_source_type(source)
            FROM unnest(cast(:reportIds AS text[]), cast(:assetIds AS text[]), cast(:observedAts AS timestamptz[]),
                        cast(:lats AS float8[]), cast(:lons AS float8[]), cast(:kinds AS text[]),
                        cast(:speeds AS float8[]), cast(:headings AS float8[]), cast(:sources AS text[]))
                 AS t(report_id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source)
            ON CONFLICT (id) DO NOTHING
            RETURNING id
            """;

    private static final String TRACK_SELECT = """
            SELECT id AS report_id, observed_at, lat, lon, source,
                   coalesce(source_type, report_source_type(source)) AS source_type
            FROM report
            WHERE asset_id = :assetId AND observed_at >= :from AND observed_at <= :to
            """;
    private static final String TRACK_SOURCE_TYPE =
            "  AND coalesce(source_type, report_source_type(source)) = :sourceType\n";
    private static final String TRACK_ORDER = "ORDER BY observed_at, id";

    private static final String REPORT_ID = "report_id";
    private static final String OBSERVED_AT = "observed_at";
    private static final String LAT = "lat";
    private static final String LON = "lon";
    private static final String SOURCE = "source";
    private static final String SOURCE_TYPE = "source_type";
    private static final String SOURCE_TYPE_PARAMETER = "sourceType";

    private static final Instant MIN_INSTANT = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant MAX_INSTANT = Instant.parse("9999-12-31T23:59:59Z");

    private final EntityManager entityManager;

    public ReportAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Set<String> insertNew(List<Report> reports) {
        if (reports.isEmpty()) {
            return Set.of();
        }
        List<String> stored = entityManager.createNativeQuery(INSERT_NEW, String.class)
                .setParameter("reportIds", SqlArrays.text(reports, Report::reportId))
                .setParameter("assetIds", SqlArrays.text(reports, Report::assetId))
                .setParameter("observedAts", SqlArrays.instants(reports, Report::observedAt))
                .setParameter("lats", SqlArrays.numbers(reports, Report::lat))
                .setParameter("lons", SqlArrays.numbers(reports, Report::lon))
                .setParameter("kinds", SqlArrays.text(reports, Report::kind))
                .setParameter("speeds", SqlArrays.numbers(reports, Report::speedKn))
                .setParameter("headings", SqlArrays.numbers(reports, Report::headingDeg))
                .setParameter("sources", SqlArrays.text(reports, Report::source))
                .getResultList();
        return new HashSet<>(stored);
    }

    @Override
    public Page<TrackPoint> findTrack(String assetId, TrackFilter filter, int limit) {
        boolean bySourceType = filter.sourceType() != null;
        String sql = TRACK_SELECT + (bySourceType ? TRACK_SOURCE_TYPE : "") + TRACK_ORDER;
        NativeQuery<Tuple> query = entityManager.createNativeQuery(sql, Tuple.class).unwrap(NativeQuery.class);
        query.addScalar(REPORT_ID, StandardBasicTypes.STRING)
                .addScalar(OBSERVED_AT, StandardBasicTypes.INSTANT)
                .addScalar(LAT, StandardBasicTypes.DOUBLE)
                .addScalar(LON, StandardBasicTypes.DOUBLE)
                .addScalar(SOURCE, StandardBasicTypes.STRING)
                .addScalar(SOURCE_TYPE, StandardBasicTypes.STRING)
                .setParameter("assetId", assetId)
                .setParameter("from", filter.from() == null ? MIN_INSTANT : filter.from())
                .setParameter("to", filter.to() == null ? MAX_INSTANT : filter.to());
        if (bySourceType) {
            query.setParameter(SOURCE_TYPE_PARAMETER, filter.sourceType().name());
        }
        List<TrackPoint> rows = query.setMaxResults(limit + 1).getResultList().stream()
                .map(ReportAdapter::toTrackPoint).toList();
        return Page.ofOverfetched(rows, limit);
    }

    private static TrackPoint toTrackPoint(Tuple row) {
        return new TrackPoint(row.get(REPORT_ID, String.class), row.get(OBSERVED_AT, Instant.class),
                row.get(LAT, Double.class), row.get(LON, Double.class), row.get(SOURCE, String.class),
                SourceType.valueOf(row.get(SOURCE_TYPE, String.class)));
    }
}
