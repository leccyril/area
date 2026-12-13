package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.support.IntegrationTest;
import org.junit.jupiter.api.Test;

class SmokeIT extends IntegrationTest {

    @Test
    void should_accept_report_and_expose_current_position_when_valid_line() {
        var response = ingest(report("r-1", "AST-00001", "2026-11-02T06:00:00.000Z", 38.3, 168.4));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body(response).get("accepted").asInt()).isEqualTo(1);
        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001")).get("reportId").asText()).isEqualTo("r-1");
        assertThat(body(get(operator(1), "/api/v1/alerts")).get("items")).hasSize(1);
        assertThat(body(get(FEED, "/api/v1/stats")).get("alerts").get("open").asInt()).isEqualTo(1);
    }
}
