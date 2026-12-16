package com.area.core.service;

import static com.area.common.Constants.*;

import com.area.core.entity.ParsedLine;
import com.area.core.entity.RejectionCode;
import com.area.core.entity.Report;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

public class ReportLineParser {

    private final ObjectMapper mapper = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    public ParsedLine parse(int line, String raw) {
        var node = readObject(raw);
        if (node == null) {
            return rejected(line, RejectionCode.MALFORMED_JSON, "The line is not a JSON object", raw);
        }
        var missing = REQUIRED_FIELDS.stream().filter(field -> isMissing(node.get(field))).findFirst();
        if (missing.isPresent()) {
            return rejected(line, RejectionCode.MISSING_FIELD, missing.get() + " is required", raw);
        }
        if (!isCoordinate(node.get(LAT_FIELD), MAX_LAT) || !isCoordinate(node.get(LON_FIELD), MAX_LON)) {
            return rejected(line, RejectionCode.INVALID_COORDINATE, "lat or lon is not a number in range", raw);
        }
        var observedAt = readInstant(node.get(OBSERVED_AT_FIELD));
        if (observedAt == null) {
            return rejected(line, RejectionCode.INVALID_TIMESTAMP, "observedAt is not an ISO-8601 instant", raw);
        }
        if (!isValidAssetId(node.get(ASSET_ID_FIELD)) || !isValidReportId(node.get(REPORT_ID_FIELD))) {
            return rejected(line, RejectionCode.INVALID_FIELD, "assetId or reportId breaks its rule", raw);
        }
        return new ParsedLine.Valid(line, toReport(node, observedAt));
    }

    public ParsedLine undecodable(int line, String lossyRaw) {
        return rejected(line, RejectionCode.MALFORMED_JSON, "The line is not valid UTF-8", lossyRaw);
    }

    private JsonNode readObject(String raw) {
        try {
            var node = mapper.readTree(raw);
            return node != null && node.isObject() ? node : null;
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private static boolean isMissing(JsonNode value) {
        return value == null || value.isNull() || (value.isTextual() && value.textValue().isEmpty());
    }

    private static boolean isCoordinate(JsonNode value, double bound) {
        if (!value.isNumber()) {
            return false;
        }
        var number = value.doubleValue();
        return Double.isFinite(number) && number >= -bound && number <= bound;
    }

    private static Instant readInstant(JsonNode value) {
        if (!value.isTextual()) {
            return null;
        }
        try {
            var parsed = OffsetDateTime.parse(value.textValue(), DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            var instant = parsed.toInstant().truncatedTo(ChronoUnit.MILLIS);
            var utcYear = instant.atOffset(java.time.ZoneOffset.UTC).getYear();
            return utcYear >= MIN_YEAR && utcYear <= MAX_YEAR ? instant : null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static boolean isValidAssetId(JsonNode value) {
        return value.isTextual() && ASSET_ID_PATTERN.matcher(value.textValue()).matches();
    }

    private static boolean isValidReportId(JsonNode value) {
        return value.isTextual() && isStorable(value.textValue(), MAX_REPORT_ID_LENGTH);
    }

    private static boolean isStorable(String text, int maxLength) {
        return text.codePointCount(0, text.length()) <= maxLength
                && text.indexOf('\u0000') < 0
                && StandardCharsets.UTF_8.newEncoder().canEncode(text);
    }

    private static Report toReport(JsonNode node, Instant observedAt) {
        return new Report(
                node.get(REPORT_ID_FIELD).textValue(),
                node.get(ASSET_ID_FIELD).textValue(),
                observedAt,
                node.get(LAT_FIELD).doubleValue(),
                node.get(LON_FIELD).doubleValue(),
                optionalText(node.get(KIND_FIELD)),
                optionalNumber(node.get(SPEED_KN_FIELD)),
                optionalNumber(node.get(HEADING_DEG_FIELD)),
                optionalText(node.get(SOURCE_FIELD)));
    }

    private static String optionalText(JsonNode value) {
        var usable = value != null && value.isTextual() && isStorable(value.textValue(), MAX_OPTIONAL_TEXT_LENGTH);
        return usable ? value.textValue() : null;
    }

    private static Double optionalNumber(JsonNode value) {
        var usable = value != null && value.isNumber() && Double.isFinite(value.doubleValue());
        return usable ? value.doubleValue() : null;
    }

    private static ParsedLine rejected(int line, RejectionCode code, String detail, String raw) {
        var clean = raw.replace("\u0000", "");
        var stored = clean.length() > MAX_STORED_RAW_LENGTH ? clean.substring(0, MAX_STORED_RAW_LENGTH) : clean;
        return new ParsedLine.Rejected(line, code, detail, stored);
    }
}
