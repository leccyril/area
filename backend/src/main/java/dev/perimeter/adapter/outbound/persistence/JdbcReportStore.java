package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.entity.Page;
import dev.perimeter.core.entity.Report;
import dev.perimeter.core.entity.SourceType;
import dev.perimeter.core.entity.TrackPoint;
import dev.perimeter.core.port.ReportStore;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcReportStore implements ReportStore {

    private static final String INSERT_NEW = """
            INSERT INTO report (report_id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source,
                                source_type)
            SELECT report_id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source,
                   report_source_type(source)
            FROM unnest(?::text[], ?::text[], ?::timestamptz[], ?::float8[], ?::float8[],
                        ?::text[], ?::float8[], ?::float8[], ?::text[])
                 AS t(report_id, asset_id, observed_at, lat, lon, kind, speed_kn, heading_deg, source)
            ON CONFLICT (report_id) DO NOTHING
            RETURNING report_id
            """;

    private static final String FIND_TRACK = """
            SELECT report_id, observed_at, lat, lon, source,
                   coalesce(source_type, report_source_type(source)) AS source_type
            FROM report
            WHERE asset_id = ? AND observed_at >= ? AND observed_at <= ?
              AND (?::text IS NULL OR coalesce(source_type, report_source_type(source)) = ?)
            ORDER BY observed_at, report_id
            LIMIT ?
            """;

    private static final Instant MIN_INSTANT = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant MAX_INSTANT = Instant.parse("9999-12-31T23:59:59Z");

    private final JdbcTemplate jdbc;

    public JdbcReportStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<String> insertNew(List<Report> reports) {
        if (reports.isEmpty()) {
            return Set.of();
        }
        List<String> stored = jdbc.query(connection -> {
            var statement = connection.prepareStatement(INSERT_NEW);
            statement.setArray(1, SqlArrays.text(connection, reports, Report::reportId));
            statement.setArray(2, SqlArrays.text(connection, reports, Report::assetId));
            statement.setArray(3, SqlArrays.instants(connection, reports, Report::observedAt));
            statement.setArray(4, SqlArrays.numbers(connection, reports, Report::lat));
            statement.setArray(5, SqlArrays.numbers(connection, reports, Report::lon));
            statement.setArray(6, SqlArrays.text(connection, reports, Report::kind));
            statement.setArray(7, SqlArrays.numbers(connection, reports, Report::speedKn));
            statement.setArray(8, SqlArrays.numbers(connection, reports, Report::headingDeg));
            statement.setArray(9, SqlArrays.text(connection, reports, Report::source));
            return statement;
        }, (row, index) -> row.getString(1));
        return new HashSet<>(stored);
    }

    @Override
    public Page<TrackPoint> findTrack(String assetId, TrackFilter filter, int limit) {
        String sourceType = filter.sourceType() == null ? null : filter.sourceType().name();
        List<TrackPoint> rows = jdbc.query(FIND_TRACK,
                (row, index) -> new TrackPoint(row.getString("report_id"), row.getTimestamp("observed_at").toInstant(),
                        row.getDouble("lat"), row.getDouble("lon"), row.getString("source"),
                        SourceType.valueOf(row.getString("source_type"))),
                assetId, Timestamp.from(filter.from() == null ? MIN_INSTANT : filter.from()),
                Timestamp.from(filter.to() == null ? MAX_INSTANT : filter.to()), sourceType, sourceType, limit + 1);
        return Page.ofOverfetched(rows, limit);
    }
}
