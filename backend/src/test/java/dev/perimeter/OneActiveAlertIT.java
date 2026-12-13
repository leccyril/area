package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.perimeter.support.IntegrationTest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class OneActiveAlertIT extends IntegrationTest {

    private static final int BATCHES = 16;

    @Test
    void should_never_hold_two_active_alerts_when_entries_are_delivered_in_parallel_to_both_instances() {
        int[] ports = bothInstancePorts();
        List<Callable<HttpResponse<String>>> deliveries = new ArrayList<>();
        for (int i = 0; i < BATCHES; i++) {
            int minute = i;
            int instancePort = ports[i % ports.length];
            String batch = report("out-" + i, "AST-00001", "2026-11-02T06:%02d:00.000Z".formatted(minute), OUTSIDE_LAT, OUTSIDE_LON)
                    + "\n" + report("in-" + i, "AST-00001", "2026-11-02T06:%02d:30.000Z".formatted(minute),
                            INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON);
            deliveries.add(() -> ingestOn(instancePort, batch));
        }

        inParallel(deliveries);

        assertThat(count("SELECT count(*) FROM alert WHERE status IN ('OPEN', 'CLAIMED')")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM alert")).isEqualTo(1);
    }

    @Test
    void should_refuse_second_active_alert_in_database_when_application_is_bypassed() {
        openAlertFor("AST-00001");

        assertThatThrownBy(() -> ownerJdbc().update("""
                INSERT INTO alert (asset_id, zone_id, status, trigger_report_id, trigger_observed_at)
                VALUES ('AST-00001', 'Z-01', 'OPEN', 'trigger-AST-00001', now())
                """)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void should_raise_new_alert_on_next_entry_only_after_previous_one_is_resolved() {
        String alertId = openAlertFor("AST-00001");
        ingest(report("out-1", "AST-00001", "2026-11-02T06:01:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));
        ingest(report("in-2", "AST-00001", "2026-11-02T06:02:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));
        assertThat(count("SELECT count(*) FROM alert")).isEqualTo(1);

        post(operator(1), "/api/v1/alerts/" + alertId + "/claim", "");
        post(operator(1), "/api/v1/alerts/" + alertId + "/resolve", "{\"note\":\"checked\"}");
        ingest(report("stay", "AST-00001", "2026-11-02T06:03:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));
        assertThat(count("SELECT count(*) FROM alert")).isEqualTo(1);

        ingest(report("out-3", "AST-00001", "2026-11-02T06:04:00.000Z", OUTSIDE_LAT, OUTSIDE_LON));
        ingest(report("in-4", "AST-00001", "2026-11-02T06:05:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));

        assertThat(count("SELECT count(*) FROM alert")).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM alert WHERE status = 'OPEN'")).isEqualTo(1);
    }

    @Test
    void should_raise_one_alert_per_zone_and_none_for_advisory_when_zones_overlap() {
        ingest(report("overlap", "AST-00001", "2026-11-02T06:00:00.000Z", 32.6, 174.8));
        ingest(report("advisory", "AST-00002", "2026-11-02T06:00:00.000Z", 40.8, 169.9));
        ingest(report("hole", "AST-00003", "2026-11-02T06:00:00.000Z", 39.6, 173.2));
        ingest(report("antimeridian", "AST-00004", "2026-11-02T06:00:00.000Z", 34.5, -179.8));
        ingest(report("same-latitude-far-west", "AST-00005", "2026-11-02T06:00:00.000Z", 34.5, 170.0));

        assertThat(ownerJdbc().queryForList("SELECT asset_id || ':' || zone_id FROM alert ORDER BY 1", String.class))
                .containsExactly("AST-00001:Z-04", "AST-00001:Z-05", "AST-00004:Z-08");
    }
}
