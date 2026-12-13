package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.support.IntegrationTest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

class ExactlyOnceIT extends IntegrationTest {

    private static final int DELIVERIES = 12;

    @Test
    void should_store_each_report_once_when_same_batch_is_delivered_in_parallel_to_both_instances() {
        StringBuilder batch = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            batch.append(report("r-" + i, "AST-%05d".formatted(i % 20), "2026-11-02T06:00:%02d.000Z".formatted(i % 60),
                    INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON)).append('\n');
        }
        int[] ports = bothInstancePorts();
        List<Callable<HttpResponse<String>>> deliveries = new ArrayList<>();
        for (int i = 0; i < DELIVERIES; i++) {
            int instancePort = ports[i % ports.length];
            deliveries.add(() -> ingestOn(instancePort, batch.toString()));
        }

        List<HttpResponse<String>> responses = inParallel(deliveries);

        assertThat(responses).allSatisfy(response -> assertThat(response.statusCode()).isEqualTo(200));
        assertThat(responses.stream().mapToInt(response -> body(response).get("accepted").asInt()).sum()).isEqualTo(200);
        assertThat(count("SELECT count(*) FROM report")).isEqualTo(200);
        assertThat(count("SELECT count(*) FROM alert")).isEqualTo(20);
        assertThat(count("SELECT count(*) FROM alert_audit")).isEqualTo(20);
        assertThat(body(get(FEED, "/api/v1/stats")).get("duplicates").asInt()).isEqualTo(200 * (DELIVERIES - 1));
    }

    @Test
    void should_change_nothing_when_report_is_delivered_again_later_with_different_content() {
        ingest(report("r-1", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));
        String positionBefore = get(operator(1), "/api/v1/assets/AST-00001").body();

        var again = ingest(report("r-1", "AST-00001", "2026-11-02T07:00:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));

        assertThat(body(again).get("duplicates").asInt()).isEqualTo(1);
        assertThat(get(operator(1), "/api/v1/assets/AST-00001").body()).isEqualTo(positionBefore);
        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001/track")).get("items")).hasSize(1);
        assertThat(count("SELECT count(*) FROM alert")).isZero();
    }

    @Test
    void should_count_second_line_as_duplicate_when_report_id_repeats_inside_one_batch() {
        var response = ingest(report("r-1", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON) + "\n"
                + report("r-1", "AST-00001", "2026-11-02T06:00:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));

        assertThat(body(response).get("accepted").asInt()).isEqualTo(1);
        assertThat(body(response).get("duplicates").asInt()).isEqualTo(1);
        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001")).get("lat").asDouble()).isEqualTo(OUTSIDE_LAT);
    }
}
