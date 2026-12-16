package com.area.infrastructure.migration;

import static com.area.common.Constants.*;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

public final class BackfillCommand {

    private static final String NEXT_BATCH = """
            WITH batch AS (
                SELECT report_id FROM report
                WHERE report_id > ? AND source_type IS NULL
                ORDER BY report_id LIMIT ?
            ), updated AS (
                UPDATE report SET source_type = report_source_type(source)
                FROM batch WHERE report.report_id = batch.report_id
                RETURNING report.report_id
            )
            SELECT count(*), max(report_id) FROM updated
            """;

    private BackfillCommand() {
    }

    public static void run(Map<String, String> environment) throws SQLException, InterruptedException {
        var settings = new Settings(environment);
        var batchSize = Integer.parseInt(
                settings.optional("BACKFILL_BATCH_SIZE", String.valueOf(DEFAULT_BACKFILL_BATCH_SIZE)));
        var minPause = Long.parseLong(
                settings.optional("BACKFILL_MIN_PAUSE_MS", String.valueOf(DEFAULT_BACKFILL_PAUSE_MILLIS)));
        try (var connection = DriverManager.getConnection(settings.required("DB_URL"),
                settings.required("DB_OWNER_USER"), settings.required("DB_OWNER_PASSWORD"))) {
            try (var statement = connection.createStatement()) {
                statement.execute("SET lock_timeout = '3s'");
            }
            var total = backfill(connection, batchSize, minPause);
            System.out.println("{\"message\":\"backfill finished\",\"rowsUpdated\":" + total
                    + ",\"rowsStillNull\":" + countMissing(connection) + "}");
        }
    }

    private static long backfill(Connection connection, int batchSize, long minPause)
            throws SQLException, InterruptedException {
        var total = 0L;
        var nextLog = BACKFILL_LOG_EVERY_ROWS;
        var lastId = "";
        while (lastId != null) {
            var started = System.nanoTime();
            var batch = updateBatch(connection, lastId, batchSize);
            total += batch.rows();
            lastId = batch.rows() == 0 ? null : batch.lastId();
            if (total >= nextLog) {
                System.out.println("{\"message\":\"backfill progress\",\"rowsUpdated\":" + total + "}");
                nextLog += BACKFILL_LOG_EVERY_ROWS;
            }
            var workMillis = (System.nanoTime() - started) / NANOS_PER_MILLI;
            Thread.sleep(Math.max(minPause, workMillis));
        }
        return total;
    }

    private static Batch updateBatch(Connection connection, String afterId, int batchSize) throws SQLException {
        try (var statement = connection.prepareStatement(NEXT_BATCH)) {
            statement.setString(1, afterId);
            statement.setInt(2, batchSize);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return new Batch(rows.getLong(1), rows.getString(2));
            }
        }
    }

    private static long countMissing(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
                var rows = statement.executeQuery("SELECT count(*) FROM report WHERE source_type IS NULL")) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private record Batch(long rows, String lastId) {
    }
}
