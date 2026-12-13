package dev.perimeter.infrastructure.migration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.regex.Pattern;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;

public final class MigrationCommand {

    private static final Pattern ROLE_NAME = Pattern.compile("^[a-z_][a-z0-9_]{0,62}$");
    private static final String LATEST = "latest";

    private MigrationCommand() {
    }

    public static void run(Map<String, String> environment) throws SQLException {
        String url = required(environment, "DB_URL");
        String owner = required(environment, "DB_OWNER_USER");
        String ownerPassword = required(environment, "DB_OWNER_PASSWORD");
        String appRole = required(environment, "DB_APP_USER");
        if (!ROLE_NAME.matcher(appRole).matches()) {
            throw new IllegalArgumentException("DB_APP_USER is not a valid role name");
        }
        try (Connection connection = DriverManager.getConnection(url, owner, ownerPassword)) {
            ensureAppRole(connection, appRole, required(environment, "DB_APP_PASSWORD"));
        }
        MigrateResult result = Flyway.configure()
                .dataSource(url, owner, ownerPassword)
                .locations("classpath:db/migration")
                .placeholders(Map.of("appRole", appRole))
                .target(environment.getOrDefault("MIGRATE_TARGET", LATEST))
                .load()
                .migrate();
        System.out.println("{\"message\":\"migration finished\",\"schemaVersion\":\"" + result.targetSchemaVersion
                + "\",\"applied\":" + result.migrationsExecuted + "}");
    }

    private static void ensureAppRole(Connection connection, String role, String password) throws SQLException {
        boolean exists;
        try (PreparedStatement lookup = connection.prepareStatement("SELECT 1 FROM pg_roles WHERE rolname = ?")) {
            lookup.setString(1, role);
            try (ResultSet rows = lookup.executeQuery()) {
                exists = rows.next();
            }
        }
        String verb = exists ? "ALTER" : "CREATE";
        try (Statement statement = connection.createStatement()) {
            statement.execute(verb + " ROLE " + role + " LOGIN PASSWORD " + quoteLiteral(password));
        }
    }

    private static String quoteLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private static String required(Map<String, String> environment, String name) {
        String value = environment.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }
}
