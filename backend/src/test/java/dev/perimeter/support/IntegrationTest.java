package dev.perimeter.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.perimeter.PerimeterApplication;
import dev.perimeter.infrastructure.migration.MigrationCommand;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class IntegrationTest {

    protected static final String FEED = "feed";
    protected static final String SUPERVISOR = "sup01";
    protected static final String PASSWORD = "test-password";
    protected static final double INSIDE_ALPHA_LAT = 38.3;
    protected static final double INSIDE_ALPHA_LON = 168.4;
    protected static final double OUTSIDE_LAT = 20.0;
    protected static final double OUTSIDE_LON = 150.0;
    private static final String APP_ROLE = "perimeter_app";
    private static final String APP_PASSWORD = "app-test-password";

    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
        try {
            MigrationCommand.run(ownerSettings());
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    protected final HttpClient http = HttpClient.newHttpClient();
    protected final ObjectMapper json = new ObjectMapper();
    private final Map<String, String> tokens = new ConcurrentHashMap<>();

    @LocalServerPort
    protected int port;

    @Autowired
    protected JdbcTemplate appJdbc;

    @Autowired
    private Environment environment;

    private static ConfigurableApplicationContext secondInstance;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        Path directory = Files.createTempDirectory("perimeter-test");
        Path users = directory.resolve("users.json");
        Files.writeString(users, usersJson());
        Path secret = directory.resolve("jwt.key");
        Files.writeString(secret, "integration-test-signing-key-0123456789abcdef");
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> APP_ROLE);
        registry.add("spring.datasource.password", () -> APP_PASSWORD);
        registry.add("app.users-file", users::toString);
        registry.add("app.jwt-secret-file", secret::toString);
        registry.add("app.stream.flush-interval", () -> "50ms");
        registry.add("management.server.port", () -> "0");
    }

    @BeforeEach
    void cleanDatabase() {
        ownerJdbc().execute("""
                ALTER TABLE alert_audit DISABLE TRIGGER alert_audit_append_only;
                TRUNCATE alert_audit, alert, asset_position, asset, report, rejected_line, ingest_counter RESTART IDENTITY;
                ALTER TABLE alert_audit ENABLE TRIGGER alert_audit_append_only;
                """);
    }

    protected static Map<String, String> ownerSettings() {
        return Map.of(
                "DB_URL", POSTGRES.getJdbcUrl(),
                "DB_OWNER_USER", POSTGRES.getUsername(),
                "DB_OWNER_PASSWORD", POSTGRES.getPassword(),
                "DB_APP_USER", APP_ROLE,
                "DB_APP_PASSWORD", APP_PASSWORD,
                "BACKFILL_MIN_PAUSE_MS", "0");
    }

    protected JdbcTemplate ownerJdbc() {
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        return new JdbcTemplate(dataSource);
    }

    protected String operator(int number) {
        return "op%02d".formatted(number);
    }

    protected String token(String username) {
        return tokens.computeIfAbsent(username, name -> {
            HttpResponse<String> response = send(HttpRequest.newBuilder(uri("/api/v1/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{\"username\":\"" + name + "\",\"password\":\"" + PASSWORD + "\"}"))
                    .build());
            return body(response).get("accessToken").asText();
        });
    }

    protected synchronized int secondInstancePort() {
        if (secondInstance == null) {
            secondInstance = new SpringApplicationBuilder(PerimeterApplication.class)
                    .run(
                            "--spring.datasource.url=" + environment.getProperty("spring.datasource.url"),
                            "--spring.datasource.username=" + APP_ROLE,
                            "--spring.datasource.password=" + APP_PASSWORD,
                            "--app.users-file=" + environment.getProperty("app.users-file"),
                            "--app.jwt-secret-file=" + environment.getProperty("app.jwt-secret-file"),
                            "--app.instance-id=second",
                            "--server.port=0",
                            "--management.server.port=0",
                            "--spring.jmx.enabled=false");
        }
        return Integer.parseInt(secondInstance.getEnvironment().getProperty("local.server.port"));
    }

    protected int[] bothInstancePorts() {
        return new int[] {port, secondInstancePort()};
    }

    protected <T> List<T> inParallel(List<Callable<T>> tasks) {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> future : futures) {
                results.add(future.get());
            }
            return results;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected HttpResponse<String> ingestOn(int instancePort, String ndjson) {
        return send(HttpRequest.newBuilder(URI.create("http://localhost:" + instancePort + "/api/v1/reports/batch"))
                .header("Authorization", "Bearer " + token(FEED))
                .header("Content-Type", "application/x-ndjson")
                .POST(HttpRequest.BodyPublishers.ofString(ndjson))
                .build());
    }

    protected HttpResponse<String> postOn(int instancePort, String username, String path, String jsonBody) {
        return send(HttpRequest.newBuilder(URI.create("http://localhost:" + instancePort + path))
                .header("Authorization", "Bearer " + token(username))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build());
    }

    protected long count(String sql, Object... arguments) {
        Long value = ownerJdbc().queryForObject(sql, Long.class, arguments);
        return value == null ? 0 : value;
    }

    protected String openAlertFor(String assetId) {
        ingest(report("trigger-" + assetId, assetId, "2026-11-02T06:00:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));
        return body(get(operator(1), "/api/v1/alerts?assetId=" + assetId)).get("items").get(0).get("alertId").asText();
    }

    protected HttpResponse<String> get(String username, String path) {
        return send(HttpRequest.newBuilder(uri(path)).header("Authorization", "Bearer " + token(username)).GET().build());
    }

    protected HttpResponse<String> post(String username, String path, String jsonBody) {
        return send(HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token(username))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .build());
    }

    protected HttpResponse<String> ingest(String ndjson) {
        return send(HttpRequest.newBuilder(uri("/api/v1/reports/batch"))
                .header("Authorization", "Bearer " + token(FEED))
                .header("Content-Type", "application/x-ndjson")
                .POST(HttpRequest.BodyPublishers.ofString(ndjson))
                .build());
    }

    protected HttpResponse<String> send(HttpRequest request) {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    protected JsonNode body(HttpResponse<String> response) {
        try {
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new IllegalStateException(response.body(), e);
        }
    }

    protected URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    protected static String report(String reportId, String assetId, String observedAt, double lat, double lon) {
        return "{\"reportId\":\"%s\",\"assetId\":\"%s\",\"observedAt\":\"%s\",\"lat\":%s,\"lon\":%s,\"source\":\"SAT-1\"}"
                .formatted(reportId, assetId, observedAt, lat, lon);
    }

    private static String usersJson() {
        StringBuilder users = new StringBuilder("[")
                .append(user(FEED, "INGEST")).append(',').append(user(SUPERVISOR, "SUPERVISOR"));
        for (int i = 1; i <= 20; i++) {
            users.append(',').append(user("op%02d".formatted(i), "OPERATOR"));
        }
        return users.append(']').toString();
    }

    private static String user(String username, String role) {
        return "{\"username\":\"%s\",\"role\":\"%s\",\"password\":\"%s\"}".formatted(username, role, PASSWORD);
    }
}
