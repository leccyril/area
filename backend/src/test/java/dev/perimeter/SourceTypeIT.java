package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import dev.perimeter.infrastructure.migration.BackfillCommand;
import dev.perimeter.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SourceTypeIT extends IntegrationTest {

    private static final String LINE =
            "{\"reportId\":\"%s\",\"assetId\":\"AST-00001\",\"observedAt\":\"2026-11-02T06:00:0%d.000Z\",\"lat\":1,\"lon\":1%s}";

    @Test
    void should_derive_source_type_from_prefix_and_filter_track_by_it() {
        ingest(String.join("\n",
                LINE.formatted("sat", 1, ",\"source\":\"SAT-2\""),
                LINE.formatted("gnd", 2, ",\"source\":\"GND-1\""),
                LINE.formatted("mob", 3, ",\"source\":\"MOB-1\""),
                LINE.formatted("other", 4, ",\"source\":\"XYZ-9\""),
                LINE.formatted("lower", 5, ",\"source\":\"sat-1\""),
                LINE.formatted("null", 6, ",\"source\":null"),
                LINE.formatted("absent", 7, "")));

        JsonNode all = body(get(operator(1), "/api/v1/assets/AST-00001/track")).get("items");
        JsonNode unknown = body(get(operator(1), "/api/v1/assets/AST-00001/track?sourceType=UNKNOWN")).get("items");

        assertThat(sourceTypes(all)).containsExactly(
                "SATELLITE", "GROUND", "MOBILE", "UNKNOWN", "UNKNOWN", "UNKNOWN", "UNKNOWN");
        assertThat(unknown).extracting(point -> point.get("reportId").asText())
                .containsExactly("other", "lower", "null", "absent");
        assertThat(get(operator(1), "/api/v1/assets/AST-00001/track?sourceType=RADAR").statusCode()).isEqualTo(400);
    }

    @Test
    void should_fill_source_type_when_row_is_written_by_the_previous_version() {
        ownerJdbc().update("""
                INSERT INTO report (report_id, asset_id, observed_at, lat, lon, source)
                VALUES ('old-writer', 'AST-00001', now(), 1, 1, 'GND-2')
                """);

        assertThat(ownerJdbc().queryForObject("SELECT source_type FROM report WHERE report_id = 'old-writer'",
                String.class)).isEqualTo("GROUND");
    }

    @Test
    void should_answer_with_source_type_before_and_after_backfill_of_rows_older_than_the_column() throws Exception {
        ingest(LINE.formatted("legacy", 1, ",\"source\":\"MOB-7\""));
        ownerJdbc().execute("""
                ALTER TABLE report ALTER COLUMN source_type DROP NOT NULL;
                UPDATE report SET source_type = NULL;
                """);
        try {
            JsonNode before = body(get(operator(1), "/api/v1/assets/AST-00001/track?sourceType=MOBILE")).get("items");

            BackfillCommand.run(ownerSettings());

            assertThat(sourceTypes(before)).containsExactly("MOBILE");
            assertThat(count("SELECT count(*) FROM report WHERE source_type IS NULL")).isZero();
        } finally {
            ownerJdbc().execute("ALTER TABLE report ALTER COLUMN source_type SET NOT NULL");
        }
    }

    private static List<String> sourceTypes(JsonNode points) {
        List<String> types = new ArrayList<>();
        points.forEach(point -> types.add(point.get("sourceType").asText()));
        return types;
    }
}
