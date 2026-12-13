package dev.perimeter.core;

import static org.assertj.core.api.Assertions.assertThat;

import dev.perimeter.core.entity.ParsedLine;
import dev.perimeter.core.entity.RejectionCode;
import dev.perimeter.core.usecase.ReportLineParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReportLineParserTest {

    private static final String TEMPLATE =
            "{\"reportId\":%s,\"assetId\":%s,\"observedAt\":%s,\"lat\":%s,\"lon\":%s}";

    private final ReportLineParser parser = new ReportLineParser();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "\"r\" | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | 35.1 | 170.2 | ",
            "\"r\" | \"AST-1\" | \"2026-11-02T10:00:05+04:00\" | -90 | 180 | ",
            "\"r\" | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | 1e999 | 1 | INVALID_COORDINATE",
            "\"r\" | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | [] | 1 | INVALID_COORDINATE",
            "\"r\" | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | 1 | -180.0001 | INVALID_COORDINATE",
            "\"r\" | \"AST-1\" | \"\" | 1 | 1 | MISSING_FIELD",
            "\"\" | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | 1 | 1 | MISSING_FIELD",
            "\"r\" | \"AST-1\" | \"2026-13-45T99:00:00Z\" | 1 | 1 | INVALID_TIMESTAMP",
            "\"r\" | \"AST-1\" | \"02/11/2026 06:01:22\" | 1 | 1 | INVALID_TIMESTAMP",
            "\"r\" | \"AST-1\" | \"yesterday\" | 1 | 1 | INVALID_TIMESTAMP",
            "\"r\" | \"AS\" | \"2026-11-02T06:00:05.120Z\" | 1 | 1 | INVALID_FIELD",
            "\"r\" | \" AST-00017\" | \"2026-11-02T06:00:05.120Z\" | 1 | 1 | INVALID_FIELD",
            "\"r\" | 17 | \"2026-11-02T06:00:05.120Z\" | 1 | 1 | INVALID_FIELD",
            "42 | \"AST-1\" | \"2026-11-02T06:00:05.120Z\" | 1 | 1 | INVALID_FIELD",
    })
    void should_return_expected_outcome_when_line_is_parsed(String reportId, String assetId, String observedAt,
            String lat, String lon, RejectionCode expected) {
        ParsedLine parsed = parser.parse(1, TEMPLATE.formatted(reportId, assetId, observedAt, lat, lon));

        if (expected == null) {
            assertThat(parsed).isInstanceOf(ParsedLine.Valid.class);
        } else {
            assertThat(parsed).isInstanceOfSatisfying(ParsedLine.Rejected.class,
                    rejected -> assertThat(rejected.code()).isEqualTo(expected));
        }
    }

    @Test
    void should_report_first_failing_rule_in_contract_order_when_several_fields_are_wrong() {
        ParsedLine parsed = parser.parse(1, TEMPLATE.formatted("\"r\"", "\"bad id\"", "\"yesterday\"", "\"N/A\"", "1"));

        assertThat(((ParsedLine.Rejected) parsed).code()).isEqualTo(RejectionCode.INVALID_COORDINATE);
    }

    @Test
    void should_reject_as_malformed_when_line_is_not_one_json_object() {
        assertThat(parser.parse(1, "\"heartbeat\"")).isInstanceOf(ParsedLine.Rejected.class);
        assertThat(parser.parse(1, "[1,2]")).isInstanceOf(ParsedLine.Rejected.class);
        assertThat(parser.parse(1, "{\"a\":1} {\"b\":2}")).isInstanceOfSatisfying(ParsedLine.Rejected.class,
                rejected -> assertThat(rejected.code()).isEqualTo(RejectionCode.MALFORMED_JSON));
    }

    @Test
    void should_truncate_observed_at_to_milliseconds_when_more_precision_is_sent() {
        ParsedLine parsed = parser.parse(1,
                TEMPLATE.formatted("\"r\"", "\"AST-1\"", "\"2026-11-02T06:00:05.120999Z\"", "1", "1"));

        assertThat(((ParsedLine.Valid) parsed).report().observedAt()).hasToString("2026-11-02T06:00:05.120Z");
    }
}
