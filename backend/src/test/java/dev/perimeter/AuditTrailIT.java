package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import dev.perimeter.support.IntegrationTest;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

class AuditTrailIT extends IntegrationTest {

    @Test
    void should_record_one_entry_per_state_change_and_none_for_repeated_commands() {
        String path = "/api/v1/alerts/" + openAlertFor("AST-00001");
        post(operator(1), path + "/claim", "");
        post(operator(1), path + "/claim", "");
        post(operator(1), path + "/release", "");
        post(operator(2), path + "/claim", "");
        post(operator(3), path + "/claim", "");
        post(operator(2), path + "/resolve", "{\"note\":\"done\"}");
        post(operator(2), path + "/resolve", "{\"note\":\"done\"}");

        List<String> trail = new ArrayList<>();
        for (JsonNode entry : body(get(operator(1), path + "/audit")).get("items")) {
            trail.add(entry.get("actor").asText() + " " + entry.get("action").asText() + " "
                    + entry.get("fromStatus").asText() + ">" + entry.get("toStatus").asText());
        }

        assertThat(trail).containsExactly(
                "system OPENED null>OPEN",
                "op01 CLAIMED OPEN>CLAIMED",
                "op01 RELEASED CLAIMED>OPEN",
                "op02 CLAIMED OPEN>CLAIMED",
                "op02 RESOLVED CLAIMED>RESOLVED");
    }

    @Test
    void should_roll_back_state_change_when_audit_entry_cannot_be_written() {
        String path = "/api/v1/alerts/" + openAlertFor("AST-00001");
        ownerJdbc().execute("ALTER TABLE alert_audit ADD CONSTRAINT refuse_claims CHECK (action <> 'CLAIMED') NOT VALID");
        try {
            var response = post(operator(1), path + "/claim", "");

            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(body(response).get("code").asText()).isEqualTo("INTERNAL_ERROR");
            assertThat(response.body()).doesNotContain("refuse_claims").doesNotContain("alert_audit");
            assertThat(body(get(operator(1), path)).get("status").asText()).isEqualTo("OPEN");
            assertThat(count("SELECT count(*) FROM alert_audit")).isEqualTo(1);
        } finally {
            ownerJdbc().execute("ALTER TABLE alert_audit DROP CONSTRAINT refuse_claims");
        }
    }

    @Test
    void should_roll_back_alert_and_report_when_opening_audit_entry_cannot_be_written() {
        ownerJdbc().execute("ALTER TABLE alert_audit ADD CONSTRAINT refuse_opening CHECK (action <> 'OPENED') NOT VALID");
        try {
            var response = ingest(report("r-1", "AST-00001", "2026-11-02T06:00:00.000Z", INSIDE_ALPHA_LAT, INSIDE_ALPHA_LON));

            assertThat(response.statusCode()).isEqualTo(500);
            assertThat(count("SELECT count(*) FROM alert")).isZero();
            assertThat(count("SELECT count(*) FROM report")).isZero();
        } finally {
            ownerJdbc().execute("ALTER TABLE alert_audit DROP CONSTRAINT refuse_opening");
        }
    }

    @Test
    void should_refuse_update_and_delete_of_audit_entries_even_for_the_schema_owner() {
        openAlertFor("AST-00001");

        assertThatThrownBy(() -> ownerJdbc().update("UPDATE alert_audit SET actor = 'nobody'"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        assertThatThrownBy(() -> ownerJdbc().update("DELETE FROM alert_audit"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
        assertThatThrownBy(() -> appJdbc.update("DELETE FROM alert_audit"))
                .isInstanceOf(DataAccessException.class);
    }
}
