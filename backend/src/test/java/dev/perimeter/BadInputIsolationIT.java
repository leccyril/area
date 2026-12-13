package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import dev.perimeter.support.IntegrationTest;
import java.net.http.HttpRequest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BadInputIsolationIT extends IntegrationTest {

    @Test
    void should_accept_good_lines_and_name_each_bad_line_when_batch_mixes_both() {
        String batch = String.join("\n",
                report("good-1", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON),
                "{\"reportId\":\"cut\",\"assetId\":\"AST-0",
                "",
                "\"heartbeat\"",
                "{\"reportId\":\"m\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":null,\"lon\":1}",
                "{\"reportId\":\"c\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":\"35.1\",\"lon\":1}",
                "{\"reportId\":\"c2\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":true,\"lon\":1}",
                "{\"reportId\":\"c3\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":90.01,\"lon\":1}",
                "{\"reportId\":\"t\",\"assetId\":\"AST-00002\",\"observedAt\":1793599517306,\"lat\":1,\"lon\":1}",
                "{\"reportId\":\"t2\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000\",\"lat\":1,\"lon\":1}",
                "{\"reportId\":\"f\",\"assetId\":\"ast-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":1,\"lon\":1}",
                "{\"reportId\":\"" + "x".repeat(65) + "\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":1,\"lon\":1}",
                "{\"reportId\":\"nul\\u0000\",\"assetId\":\"AST-00002\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":1,\"lon\":1}",
                report("good-2", "AST-00003", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));

        JsonNode result = body(ingest(batch));

        assertThat(result.get("received").asInt()).isEqualTo(13);
        assertThat(result.get("accepted").asInt()).isEqualTo(2);
        assertThat(result.get("rejected").asInt()).isEqualTo(11);
        List<String> rejections = new ArrayList<>();
        result.get("rejections").forEach(r -> rejections.add(r.get("line").asInt() + ":" + r.get("code").asText()));
        assertThat(rejections).containsExactly(
                "2:MALFORMED_JSON", "3:MALFORMED_JSON", "4:MISSING_FIELD", "5:INVALID_COORDINATE",
                "6:INVALID_COORDINATE", "7:INVALID_COORDINATE", "8:INVALID_TIMESTAMP", "9:INVALID_TIMESTAMP",
                "10:INVALID_FIELD", "11:INVALID_FIELD", "12:INVALID_FIELD");
        assertThat(body(get(FEED, "/api/v1/stats")).get("assets").asInt()).isEqualTo(2);
    }

    @Test
    void should_keep_rejected_lines_inspectable_with_reason_and_time_and_bounded_raw_text() {
        ingest("{\"reportId\":\"" + "y".repeat(100_000) + "\",\"assetId\":\"AST-00001\",\"observedAt\":"
                + "\"2026-11-02T06:00:00.000Z\",\"lat\":1,\"lon\":1}");

        JsonNode rejection = body(get(SUPERVISOR, "/api/v1/rejections")).get("items").get(0);

        assertThat(rejection.get("code").asText()).isEqualTo("INVALID_FIELD");
        assertThat(rejection.get("line").asInt()).isEqualTo(1);
        assertThat(rejection.get("receivedAt").asText()).matches("\\d{4}-\\d\\d-\\d\\dT\\d\\d:\\d\\d:\\d\\d\\.\\d{3}Z");
        assertThat(rejection.get("raw").asText()).hasSize(2000);
        assertThat(body(get(FEED, "/api/v1/stats")).get("rejected").asInt()).isEqualTo(1);
    }

    @Test
    void should_reject_line_alone_when_it_is_not_valid_utf8() {
        byte[] good = (report("good", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON) + "\n").getBytes();
        byte[] bad = {'{', '"', (byte) 0xC3, (byte) 0x28, '"', '}', '\n'};
        byte[] payload = new byte[good.length + bad.length];
        System.arraycopy(bad, 0, payload, 0, bad.length);
        System.arraycopy(good, 0, payload, bad.length, good.length);

        var response = send(HttpRequest.newBuilder(uri("/api/v1/reports/batch"))
                .header("Authorization", "Bearer " + token(FEED))
                .header("Content-Type", "application/x-ndjson")
                .POST(HttpRequest.BodyPublishers.ofByteArray(payload)).build());

        assertThat(body(response).get("accepted").asInt()).isEqualTo(1);
        assertThat(body(response).get("rejections").get(0).get("code").asText()).isEqualTo("MALFORMED_JSON");
    }

    @Test
    void should_ignore_unknown_fields_and_null_out_unusable_optional_values() {
        ingest("{\"reportId\":\"r\",\"assetId\":\"AST-00001\",\"observedAt\":\"2026-11-02T06:00:00.000Z\",\"lat\":1,"
                + "\"lon\":1,\"speedKn\":\"fast\",\"headingDeg\":271.4,\"source\":7,\"altM\":1200,\"meta\":{\"fw\":\"1\"}}");

        JsonNode position = body(get(operator(1), "/api/v1/assets/AST-00001"));

        assertThat(position.get("speedKn").isNull()).isTrue();
        assertThat(position.get("source").isNull()).isTrue();
        assertThat(position.get("headingDeg").asDouble()).isEqualTo(271.4);
    }
}
