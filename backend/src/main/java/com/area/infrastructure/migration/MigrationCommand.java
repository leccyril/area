package com.area.infrastructure.migration;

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
        var settings = new Settings(environment);
        var url = settings.required("DB_URL");
        var owner = settings.required("DB_OWNER_USER");
        var ownerPassword = settings.required("DB_OWNER_PASSWORD");
        var appRole = settings.required("DB_APP_USER");
        if (!ROLE_NAME.matcher(appRole).matches()) {
            throw new IllegalArgumentException("DB_APP_USER is not a valid role name");
        }
        try (var connection = DriverManager.getConnection(url, owner, ownerPassword)) {
            ensureAppRole(connection, appRole, settings.required("DB_APP_PASSWORD"));
        }
        var result = Flyway.configure()
                .dataSource(url, owner, ownerPassword)
                .locations("classpath:db/migration")
                .placeholders(Map.of("appRole", appRole))
                .target(settings.optional("MIGRATE_TARGET", LATEST))
                .load()
                .migrate();
        System.out.println("{\"message\":\"migration finished\",\"schemaVersion\":\"" + result.targetSchemaVersion
                + "\",\"applied\":" + result.migrationsExecuted + "}");
    }

    private static void ensureAppRole(Connection connection, String role, String password) throws SQLException {
        boolean exists;
        try (var lookup = connection.prepareStatement("SELECT 1 FROM pg_roles WHERE rolname = ?")) {
            lookup.setString(1, role);
            try (var rows = lookup.executeQuery()) {
                exists = rows.next();
            }
        }
        var verb = exists ? "ALTER" : "CREATE";
        try (var statement = connection.createStatement()) {
            statement.execute(verb + " ROLE " + role + " LOGIN PASSWORD " + quoteLiteral(password));
        }
    }

    private static String quoteLiteral(String value) {
        return "'" + value.replace("'", "''") + "'";
    }
}
