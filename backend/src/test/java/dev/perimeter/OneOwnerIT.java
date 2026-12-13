package dev.perimeter;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.support.IntegrationTest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Test;

class OneOwnerIT extends IntegrationTest {

    private static final int OPERATORS = 20;

    @Test
    void should_let_exactly_one_operator_win_when_twenty_claim_at_once_across_both_instances() {
        String alertId = openAlertFor("AST-00001");
        int[] ports = bothInstancePorts();
        List<Callable<HttpResponse<String>>> claims = new ArrayList<>();
        for (int i = 1; i <= OPERATORS; i++) {
            String username = operator(i);
            token(username);
            int instancePort = ports[i % ports.length];
            claims.add(() -> postOn(instancePort, username, "/api/v1/alerts/" + alertId + "/claim", ""));
        }

        List<HttpResponse<String>> responses = inParallel(claims);

        assertThat(responses).filteredOn(response -> response.statusCode() == 200).hasSize(1);
        assertThat(responses).filteredOn(response -> response.statusCode() == 409)
                .hasSize(OPERATORS - 1)
                .allSatisfy(response -> {
                    assertThat(body(response).get("code").asText()).isEqualTo("ALERT_ALREADY_CLAIMED");
                    assertThat(response.headers().firstValue("Content-Type")).hasValue("application/problem+json");
                });
        assertThat(count("SELECT count(*) FROM alert_audit WHERE action = 'CLAIMED'")).isEqualTo(1);
        String winner = body(responses.stream().filter(r -> r.statusCode() == 200).findFirst().orElseThrow())
                .get("claimedBy").asText();
        assertThat(body(get(operator(1), "/api/v1/alerts/" + alertId)).get("claimedBy").asText()).isEqualTo(winner);
    }

    @Test
    void should_follow_lifecycle_table_when_commands_are_repeated_or_come_from_another_user() {
        String path = "/api/v1/alerts/" + openAlertFor("AST-00001");

        assertThat(code(post(operator(1), path + "/release", ""))).isEqualTo("409 INVALID_STATE");
        assertThat(code(post(operator(1), path + "/resolve", "{\"note\":\"x\"}"))).isEqualTo("409 INVALID_STATE");
        assertThat(post(operator(1), path + "/claim", "").statusCode()).isEqualTo(200);
        assertThat(post(operator(1), path + "/claim", "").statusCode()).isEqualTo(200);
        assertThat(code(post(operator(2), path + "/claim", ""))).isEqualTo("409 ALERT_ALREADY_CLAIMED");
        assertThat(code(post(operator(2), path + "/release", ""))).isEqualTo("403 NOT_ALERT_OWNER");
        assertThat(code(post(operator(2), path + "/resolve", "{\"note\":\"x\"}"))).isEqualTo("403 NOT_ALERT_OWNER");
        assertThat(code(post(operator(1), path + "/resolve", "{\"note\":\"  \"}"))).isEqualTo("400 VALIDATION_FAILED");
        assertThat(code(post(operator(1), path + "/resolve", "{}"))).isEqualTo("400 VALIDATION_FAILED");
        assertThat(code(post(operator(1), path + "/resolve", "{\"note\":\"" + "n".repeat(501) + "\"}")))
                .isEqualTo("400 VALIDATION_FAILED");
        assertThat(post(SUPERVISOR, path + "/release", "").statusCode()).isEqualTo(200);
        assertThat(post(operator(2), path + "/claim", "").statusCode()).isEqualTo(200);
        assertThat(post(SUPERVISOR, path + "/resolve", "{\"note\":\"closed by supervisor\"}").statusCode()).isEqualTo(200);
        assertThat(post(SUPERVISOR, path + "/resolve", "{\"note\":\"again\"}").statusCode()).isEqualTo(200);
        assertThat(code(post(operator(2), path + "/resolve", "{\"note\":\"x\"}"))).isEqualTo("409 INVALID_STATE");
        assertThat(code(post(operator(2), path + "/claim", ""))).isEqualTo("409 INVALID_STATE");
        assertThat(code(post(operator(2), path + "/release", ""))).isEqualTo("409 INVALID_STATE");
        assertThat(body(get(operator(1), path)).get("resolutionNote").asText()).isEqualTo("closed by supervisor");
    }

    private String code(HttpResponse<String> response) {
        return response.statusCode() + " " + body(response).get("code").asText();
    }
}
