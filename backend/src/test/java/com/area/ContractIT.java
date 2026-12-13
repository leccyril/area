package com.area;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.area.support.IntegrationTest;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ContractIT extends IntegrationTest {

    private static final String MILLIS_UTC = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d{3}Z";

    @Test
    void should_answer_problem_json_with_catalogue_code_when_request_is_refused() {
        assertProblem(send(HttpRequest.newBuilder(uri("/api/v1/stats")).GET().build()), 401, "UNAUTHENTICATED");
        assertProblem(send(HttpRequest.newBuilder(uri("/api/v1/auth/login")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"username\":\"op01\",\"password\":\"wrong\"}")).build()),
                401, "UNAUTHENTICATED");
        assertProblem(get(FEED, "/api/v1/alerts"), 403, "FORBIDDEN");
        assertProblem(post(operator(1), "/api/v1/reports/batch", "{}"), 403, "FORBIDDEN");
        assertProblem(get(operator(1), "/api/v1/assets/AST-99999"), 404, "NOT_FOUND");
        assertProblem(get(operator(1), "/api/v1/alerts/12345"), 404, "NOT_FOUND");
        assertProblem(get(operator(1), "/api/v1/alerts/not-a-number/audit"), 404, "NOT_FOUND");
        assertProblem(get(operator(1), "/api/v1/unknown"), 404, "NOT_FOUND");
        assertProblem(get(operator(1), "/api/v1/assets"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/assets?bbox=1,2,3"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/assets?bbox=0,50,10,40"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/assets?bbox=0,0,10,10&limit=5001"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/alerts?limit=0"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/alerts?status=DONE"), 400, "VALIDATION_FAILED");
        assertProblem(get(operator(1), "/api/v1/alerts?cursor=garbage"), 400, "VALIDATION_FAILED");
        assertProblem(send(batchRequest("application/json", "{}")), 415, "UNSUPPORTED_MEDIA_TYPE");
        assertProblem(send(batchRequest("application/x-ndjson", "{}\n".repeat(1001))), 413, "PAYLOAD_TOO_LARGE");
        assertProblem(send(batchRequest("application/x-ndjson", "x".repeat(5 * 1024 * 1024 + 1))), 413, "PAYLOAD_TOO_LARGE");
    }

    @Test
    void should_echo_request_id_and_accept_charset_parameter_on_ndjson() {
        var response = send(HttpRequest.newBuilder(uri("/api/v1/reports/batch"))
                .header("Authorization", "Bearer " + token(FEED))
                .header("Content-Type", "application/x-ndjson; charset=utf-8")
                .header("X-Request-Id", "check-42")
                .POST(HttpRequest.BodyPublishers.ofString("")).build());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("X-Request-Id")).hasValue("check-42");
        assertThat(body(response).get("received").asInt()).isZero();
    }

    @Test
    void should_return_assets_of_viewport_ordered_and_bounded_including_across_the_antimeridian() {
        ingest(String.join("\n",
                report("east", "AST-00002", "2026-11-02T06:00:00.000Z", 34.5, 179.5),
                report("west", "AST-00001", "2026-11-02T06:00:00.000Z", 34.5, -179.5),
                report("far", "AST-00003", "2026-11-02T06:00:00.000Z", 34.5, 170.0)));

        JsonNode crossing = body(get(operator(1), "/api/v1/assets?bbox=179,34,-179,35"));
        JsonNode limited = body(get(operator(1), "/api/v1/assets?bbox=-180,-90,180,90&limit=2"));

        assertThat(crossing.get("items")).extracting(item -> item.get("assetId").asText())
                .containsExactly("AST-00001", "AST-00002");
        assertThat(crossing.get("truncated").asBoolean()).isFalse();
        assertThat(limited.get("items")).hasSize(2);
        assertThat(limited.get("truncated").asBoolean()).isTrue();
    }

    @Test
    void should_return_every_alert_exactly_once_when_following_the_cursor() {
        StringBuilder batch = new StringBuilder();
        for (int i = 0; i < 25; i++) {
            batch.append(report("r-" + i, "AST-%05d".formatted(i), "2026-11-02T06:00:00.000Z",
                    INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON)).append('\n');
        }
        ingest(batch.toString());

        Set<String> seen = new HashSet<>();
        String path = "/api/v1/alerts?status=OPEN&zoneId=Z-01&limit=10";
        String cursor = null;
        int pages = 0;
        do {
            JsonNode page = body(get(operator(1), cursor == null ? path : path + "&cursor=" + cursor));
            page.get("items").forEach(alert -> assertThat(seen.add(alert.get("alertId").asText())).isTrue());
            cursor = page.get("nextCursor").isNull() ? null : page.get("nextCursor").asText();
            pages++;
        } while (cursor != null);

        assertThat(seen).hasSize(25);
        assertThat(pages).isEqualTo(3);
    }

    @Test
    void should_filter_and_bound_the_track_oldest_first() {
        ingest(String.join("\n",
                report("t3", "AST-00001", "2026-11-02T06:03:00.000Z", OUTSIDE_LAT, OUTSIDE_LON),
                report("t1", "AST-00001", "2026-11-02T06:01:00.000Z", OUTSIDE_LAT, OUTSIDE_LON),
                report("t2", "AST-00001", "2026-11-02T06:02:00.000Z", OUTSIDE_LAT, OUTSIDE_LON)));

        JsonNode window = body(get(operator(1),
                "/api/v1/assets/AST-00001/track?from=2026-11-02T06:01:30.000Z&to=2026-11-02T06:03:00.000Z"));
        JsonNode bounded = body(get(operator(1), "/api/v1/assets/AST-00001/track?limit=2"));

        assertThat(window.get("items")).extracting(item -> item.get("reportId").asText()).containsExactly("t2", "t3");
        assertThat(bounded.get("items")).extracting(item -> item.get("reportId").asText()).containsExactly("t1", "t2");
        assertThat(bounded.get("truncated").asBoolean()).isTrue();
        assertProblem(get(operator(1), "/api/v1/assets/AST-00001/track?from=yesterday"), 400, "VALIDATION_FAILED");
    }

    private HttpRequest batchRequest(String contentType, String payload) {
        return HttpRequest.newBuilder(uri("/api/v1/reports/batch"))
                .header("Authorization", "Bearer " + token(FEED))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(payload)).build();
    }

    private void assertProblem(HttpResponse<String> response, int status, String code) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        JsonNode problem = body(response);
        assertThat(problem.get("code").asText()).isEqualTo(code);
        assertThat(problem.get("status").asInt()).isEqualTo(status);
        assertThat(problem.has("type")).isTrue();
        assertThat(problem.has("title")).isTrue();
    }

    @Test
    void should_keep_null_fields_and_millisecond_utc_timestamps_when_answering_with_contract_shapes() {
        String alertPath = "/api/v1/alerts/" + openAlertFor("AST-00001");

        JsonNode alert = body(get(operator(1), alertPath));
        JsonNode page = body(get(operator(1), "/api/v1/alerts"));
        JsonNode opened = body(get(operator(1), alertPath + "/audit")).get("items").get(0);
        JsonNode position = body(get(operator(1), "/api/v1/assets/AST-00001"));

        assertThat(alert.has("claimedBy") && alert.get("claimedBy").isNull()).isTrue();
        assertThat(alert.has("resolutionNote") && alert.get("resolutionNote").isNull()).isTrue();
        assertThat(page.has("nextCursor") && page.get("nextCursor").isNull()).isTrue();
        assertThat(opened.has("fromStatus") && opened.get("fromStatus").isNull()).isTrue();
        assertThat(alert.get("openedAt").asText()).matches(MILLIS_UTC);
        assertThat(opened.get("at").asText()).matches(MILLIS_UTC);
        assertThat(position.get("observedAt").asText()).isEqualTo("2026-11-02T06:00:00.000Z");
        assertThat(alert.get("status").asText()).isEqualTo("OPEN");
    }
}
