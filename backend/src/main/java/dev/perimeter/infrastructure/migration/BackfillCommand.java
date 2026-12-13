package dev.perimeter.infrastructure.migration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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
    private static final int DEFAULT_BATCH_SIZE = 5000;
    private static final long DEFAULT_MIN_PAUSE_MILLIS = 100;
    private static final long LOG_EVERY_ROWS = 100_000;
    private static final long NANOS_PER_MILLI = 1_000_000;

    private BackfillCommand() {
    }

    public static void run(Map<String, String> environment) throws SQLException, InterruptedException {
        Settings settings = new Settings(environment);
        int batchSize = Integer.parseInt(settings.optional("BACKFILL_BATCH_SIZE", String.valueOf(DEFAULT_BATCH_SIZE)));
        long minPause = Long.parseLong(settings.optional("BACKFILL_MIN_PAUSE_MS", String.valueOf(DEFAULT_MIN_PAUSE_MILLIS)));
        try (Connection connection = DriverManager.getConnection(settings.required("DB_URL"),
                settings.required("DB_OWNER_USER"), settings.required("DB_OWNER_PASSWORD"))) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET lock_timeout = '3s'");
            }
            long total = backfill(connection, batchSize, minPause);
            System.out.println("{\"message\":\"backfill finished\",\"rowsUpdated\":" + total
                    + ",\"rowsStillNull\":" + countMissing(connection) + "}");
        }
    }

    private static long backfill(Connection connection, int batchSize, long minPause)
            throws SQLException, InterruptedException {
        long total = 0;
        long nextLog = LOG_EVERY_ROWS;
        String lastId = "";
        while (lastId != null) {
            long started = System.nanoTime();
            Batch batch = updateBatch(connection, lastId, batchSize);
            total += batch.rows();
            lastId = batch.rows() == 0 ? null : batch.lastId();
            if (total >= nextLog) {
                System.out.println("{\"message\":\"backfill progress\",\"rowsUpdated\":" + total + "}");
                nextLog += LOG_EVERY_ROWS;
            }
            long workMillis = (System.nanoTime() - started) / NANOS_PER_MILLI;
            Thread.sleep(Math.max(minPause, workMillis));
        }
        return total;
    }

    private static Batch updateBatch(Connection connection, String afterId, int batchSize) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(NEXT_BATCH)) {
            statement.setString(1, afterId);
            statement.setInt(2, batchSize);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return new Batch(rows.getLong(1), rows.getString(2));
            }
        }
    }

    private static long countMissing(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT count(*) FROM report WHERE source_type IS NULL")) {
            rows.next();
            return rows.getLong(1);
        }
    }

    private record Batch(long rows, String lastId) {
    }
}
