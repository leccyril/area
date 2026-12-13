package dev.perimeter.infrastructure.migration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.Set;

public final class RollbackCommand {

    private static final Set<String> REVERSIBLE_VERSIONS = Set.of("4", "5", "6", "7");

    private RollbackCommand() {
    }

    public static void run(Map<String, String> environment, String version) throws SQLException, IOException {
        if (!REVERSIBLE_VERSIONS.contains(version)) {
            throw new IllegalArgumentException("Only migrations " + REVERSIBLE_VERSIONS + " have a rollback script");
        }
        Settings settings = new Settings(environment);
        try (Connection connection = DriverManager.getConnection(settings.required("DB_URL"),
                settings.required("DB_OWNER_USER"), settings.required("DB_OWNER_PASSWORD"))) {
            connection.setAutoCommit(false);
            requireLatestApplied(connection, version);
            try (Statement statement = connection.createStatement()) {
                statement.execute(script(version));
            }
            try (PreparedStatement history = connection.prepareStatement(
                    "DELETE FROM flyway_schema_history WHERE version = ?")) {
                history.setString(1, version);
                history.executeUpdate();
            }
            connection.commit();
        }
        System.out.println("{\"message\":\"rollback finished\",\"version\":\"" + version + "\"}");
    }

    private static void requireLatestApplied(Connection connection, String version) throws SQLException {
        try (Statement statement = connection.createStatement();
                var rows = statement.executeQuery(
                        "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1")) {
            if (!rows.next() || !version.equals(rows.getString(1))) {
                throw new IllegalStateException("Migration " + version + " is not the latest applied migration");
            }
        }
    }

    private static String script(String version) throws IOException {
        String resource = "/db/rollback/U" + version + ".sql";
        try (InputStream stream = RollbackCommand.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Missing " + resource);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
