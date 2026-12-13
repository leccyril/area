package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.support.IntegrationTest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

class EventTimeOrderIT extends IntegrationTest {

    private static final int ASSETS = 10;
    private static final int REPORTS_PER_ASSET = 60;
    private static final int BATCHES = 12;

    @Test
    void should_keep_newest_observed_report_as_current_when_reports_arrive_shuffled_and_in_parallel() {
        List<String> lines = new ArrayList<>();
        for (int asset = 0; asset < ASSETS; asset++) {
            for (int second = 0; second < REPORTS_PER_ASSET; second++) {
                lines.add(report("a%d-s%02d".formatted(asset, second), "AST-%05d".formatted(asset),
                        "2026-11-02T06:00:%02d.000Z".formatted(second), OUTSIDE_LAT, OUTSIDE_LON + second / 100.0));
            }
        }
        Collections.shuffle(lines, new Random(42));
        int[] ports = bothInstancePorts();
        List<Callable<HttpResponse<String>>> deliveries = new ArrayList<>();
        int batchSize = lines.size() / BATCHES;
        for (int i = 0; i < BATCHES; i++) {
            String batch = String.join("\n", lines.subList(i * batchSize, (i + 1) * batchSize));
            int instancePort = ports[i % ports.length];
            deliveries.add(() -> ingestOn(instancePort, batch));
        }

        inParallel(deliveries);

        for (int asset = 0; asset < ASSETS; asset++) {
            var position = body(get(operator(1), "/api/v1/assets/AST-%05d".formatted(asset)));
            assertThat(position.get("reportId").asText()).isEqualTo("a%d-s59".formatted(asset));
            assertThat(position.get("observedAt").asText()).isEqualTo("2026-11-02T06:00:59.000Z");
        }
        assertThat(count("SELECT count(*) FROM report")).isEqualTo((long) ASSETS * REPORTS_PER_ASSET);
    }

    @Test
    void should_store_late_report_in_track_without_moving_position_or_raising_alert() {
        ingest(report("new", "AST-00001", "2026-11-02T06:10:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));

        ingest(report("late", "AST-00001", "2026-11-02T06:05:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));

        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001")).get("reportId").asText()).isEqualTo("new");
        var track = body(get(operator(1), "/api/v1/assets/AST-00001/track")).get("items");
        assertThat(track).hasSize(2);
        assertThat(track.get(0).get("reportId").asText()).isEqualTo("late");
        assertThat(count("SELECT count(*) FROM alert")).isZero();
    }

    @Test
    void should_pick_same_current_report_when_two_reports_share_observed_at_whatever_the_arrival_order() {
        String first = report("tie-a", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT, OUTSIDE_LON);
        String second = report("tie-b", "AST-00001", "2026-11-02T06:00:00.000Z", OUTSIDE_LAT + 1, OUTSIDE_LON);
        String firstOther = first.replace("AST-00001", "AST-00002").replace("tie-a", "tie-c");
        String secondOther = second.replace("AST-00001", "AST-00002").replace("tie-b", "tie-d");

        ingest(first);
        ingest(second);
        ingest(secondOther);
        ingest(firstOther);

        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001")).get("reportId").asText()).isEqualTo("tie-b");
        assertThat(body(get(operator(1), "/api/v1/assets/AST-00002")).get("reportId").asText()).isEqualTo("tie-d");
    }

    @Test
    void should_accept_offset_timestamp_and_expose_it_in_utc_with_milliseconds() {
        ingest(report("r-1", "AST-00001", "2026-11-02T10:04:58.948+04:00", OUTSIDE_LAT, OUTSIDE_LON));

        assertThat(body(get(operator(1), "/api/v1/assets/AST-00001")).get("observedAt").asText())
                .isEqualTo("2026-11-02T06:04:58.948Z");
    }
}
