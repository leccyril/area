package dev.perimeter.core.usecase;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.perimeter.core.entity.ParsedLine;
import dev.perimeter.core.entity.RejectionCode;
import dev.perimeter.core.entity.Report;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ReportLineParser {

    private static final List<String> REQUIRED_FIELDS = List.of("reportId", "assetId", "observedAt", "lat", "lon");
    private static final Pattern ASSET_ID = Pattern.compile("^[A-Z0-9][A-Z0-9-]{2,31}$");
    private static final int MAX_REPORT_ID_LENGTH = 64;
    private static final int MAX_OPTIONAL_TEXT_LENGTH = 64;
    private static final int MAX_STORED_RAW_LENGTH = 2000;
    private static final int MIN_YEAR = 1;
    private static final int MAX_YEAR = 9999;
    private static final double MAX_LAT = 90.0;
    private static final double MAX_LON = 180.0;

    private final ObjectMapper mapper = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    public ParsedLine parse(int line, String raw) {
        JsonNode node = readObject(raw);
        if (node == null) {
            return rejected(line, RejectionCode.MALFORMED_JSON, "The line is not a JSON object", raw);
        }
        Optional<String> missing = REQUIRED_FIELDS.stream().filter(field -> isMissing(node.get(field))).findFirst();
        if (missing.isPresent()) {
            return rejected(line, RejectionCode.MISSING_FIELD, missing.get() + " is required", raw);
        }
        if (!isCoordinate(node.get("lat"), MAX_LAT) || !isCoordinate(node.get("lon"), MAX_LON)) {
            return rejected(line, RejectionCode.INVALID_COORDINATE, "lat or lon is not a number in range", raw);
        }
        Instant observedAt = readInstant(node.get("observedAt"));
        if (observedAt == null) {
            return rejected(line, RejectionCode.INVALID_TIMESTAMP, "observedAt is not an ISO-8601 instant", raw);
        }
        if (!isValidAssetId(node.get("assetId")) || !isValidReportId(node.get("reportId"))) {
            return rejected(line, RejectionCode.INVALID_FIELD, "assetId or reportId breaks its rule", raw);
        }
        return new ParsedLine.Valid(line, toReport(node, observedAt));
    }

    public ParsedLine undecodable(int line, String lossyRaw) {
        return rejected(line, RejectionCode.MALFORMED_JSON, "The line is not valid UTF-8", lossyRaw);
    }

    private JsonNode readObject(String raw) {
        try {
            JsonNode node = mapper.readTree(raw);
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
        double number = value.doubleValue();
        return Double.isFinite(number) && number >= -bound && number <= bound;
    }

    private static Instant readInstant(JsonNode value) {
        if (!value.isTextual()) {
            return null;
        }
        try {
            OffsetDateTime parsed = OffsetDateTime.parse(value.textValue(), DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            Instant instant = parsed.toInstant().truncatedTo(ChronoUnit.MILLIS);
            int utcYear = instant.atOffset(java.time.ZoneOffset.UTC).getYear();
            return utcYear >= MIN_YEAR && utcYear <= MAX_YEAR ? instant : null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static boolean isValidAssetId(JsonNode value) {
        return value.isTextual() && ASSET_ID.matcher(value.textValue()).matches();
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
                node.get("reportId").textValue(),
                node.get("assetId").textValue(),
                observedAt,
                node.get("lat").doubleValue(),
                node.get("lon").doubleValue(),
                optionalText(node.get("kind")),
                optionalNumber(node.get("speedKn")),
                optionalNumber(node.get("headingDeg")),
                optionalText(node.get("source")));
    }

    private static String optionalText(JsonNode value) {
        boolean usable = value != null && value.isTextual() && isStorable(value.textValue(), MAX_OPTIONAL_TEXT_LENGTH);
        return usable ? value.textValue() : null;
    }

    private static Double optionalNumber(JsonNode value) {
        boolean usable = value != null && value.isNumber() && Double.isFinite(value.doubleValue());
        return usable ? value.doubleValue() : null;
    }

    private static ParsedLine rejected(int line, RejectionCode code, String detail, String raw) {
        String clean = raw.replace("\u0000", "");
        String stored = clean.length() > MAX_STORED_RAW_LENGTH ? clean.substring(0, MAX_STORED_RAW_LENGTH) : clean;
        return new ParsedLine.Rejected(line, code, detail, stored);
    }
}
