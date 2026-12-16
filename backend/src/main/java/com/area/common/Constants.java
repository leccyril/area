package com.area.common;

import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;

public final class Constants {

    // Report format
    public static final String REPORT_ID_FIELD = "reportId";
    public static final String ASSET_ID_FIELD = "assetId";
    public static final String OBSERVED_AT_FIELD = "observedAt";
    public static final String LAT_FIELD = "lat";
    public static final String LON_FIELD = "lon";
    public static final String KIND_FIELD = "kind";
    public static final String SPEED_KN_FIELD = "speedKn";
    public static final String HEADING_DEG_FIELD = "headingDeg";
    public static final String SOURCE_FIELD = "source";
    public static final List<String> REQUIRED_FIELDS =
            List.of(REPORT_ID_FIELD, ASSET_ID_FIELD, OBSERVED_AT_FIELD, LAT_FIELD, LON_FIELD);
    public static final Pattern ASSET_ID_PATTERN = Pattern.compile("^[A-Z0-9][A-Z0-9-]{2,31}$");
    public static final int MAX_REPORT_ID_LENGTH = 64;
    public static final int MAX_OPTIONAL_TEXT_LENGTH = 64;
    public static final int MAX_STORED_RAW_LENGTH = 2000;
    public static final int MIN_YEAR = 1;
    public static final int MAX_YEAR = 9999;
    public static final double MAX_LAT = 90.0;
    public static final double MAX_LON = 180.0;

    // Report queries
    public static final String REPORT_ID_COLUMN = "report_id";
    public static final String OBSERVED_AT_COLUMN = "observed_at";
    public static final String LAT_COLUMN = "lat";
    public static final String LON_COLUMN = "lon";
    public static final String SOURCE_COLUMN = "source";
    public static final String SOURCE_TYPE_COLUMN = "source_type";
    public static final String SOURCE_TYPE_PARAMETER = "sourceType";
    public static final Instant MIN_INSTANT = Instant.parse("0001-01-01T00:00:00Z");
    public static final Instant MAX_INSTANT = Instant.parse("9999-12-31T23:59:59Z");

    // Ingest counter columns
    public static final int RECEIVED_INDEX = 0;
    public static final int ACCEPTED_INDEX = 1;
    public static final int DUPLICATES_INDEX = 2;
    public static final int REJECTED_INDEX = 3;

    // Database notifications
    public static final String POSITIONS_CHANNEL = "perimeter_positions";
    public static final String ALERTS_CHANNEL = "perimeter_alerts";
    public static final String NOTIFY_ID_SEPARATOR = ",";
    public static final int MAX_NOTIFY_PAYLOAD_LENGTH = 7000;

    // API limits
    public static final int DEFAULT_ASSETS = 1000;
    public static final int MAX_ASSETS = 5000;
    public static final int DEFAULT_TRACK = 500;
    public static final int MAX_TRACK = 5000;
    public static final int BBOX_PARTS = 4;
    public static final int DEFAULT_ALERTS = 100;
    public static final int MAX_ALERTS = 500;
    public static final String ALERT_CURSOR_PREFIX = "after:";
    public static final int DEFAULT_REJECTIONS = 100;
    public static final int MAX_REJECTIONS = 500;
    public static final int MAX_BODY_BYTES = 5 * 1024 * 1024;
    public static final int MAX_LINES = 1000;

    // Zone geometry
    public static final String GEOJSON_MULTI_POLYGON = "MultiPolygon";
    public static final String GEOJSON_TYPE = "type";
    public static final String GEOJSON_COORDINATES = "coordinates";

    // Security
    public static final String ROLE_CLAIM = "role";
    public static final int MIN_JWT_SECRET_BYTES = 32;
    public static final String HMAC_ALGORITHM = "HmacSHA256";

    // Request id
    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_MDC_KEY = "requestId";
    public static final Pattern REQUEST_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    // Metrics
    public static final String LINES_METRIC = "area.ingest.lines";
    public static final String OUTCOME_TAG = "outcome";
    public static final long SUMMARY_PERIOD_SECONDS = 10;

    // Commands
    public static final String MIGRATE_COMMAND = "migrate";
    public static final String INIT_SECRETS_COMMAND = "init-secrets";
    public static final String BACKFILL_COMMAND = "backfill";
    public static final String ROLLBACK_COMMAND = "rollback";
    public static final int DEFAULT_BACKFILL_BATCH_SIZE = 5000;
    public static final long DEFAULT_BACKFILL_PAUSE_MILLIS = 100;
    public static final long BACKFILL_LOG_EVERY_ROWS = 100_000;
    public static final long NANOS_PER_MILLI = 1_000_000;
    public static final List<String> SECRET_FILES = List.of("db-owner-password", "db-app-password", "jwt-secret");
    public static final int GENERATED_SECRET_BYTES = 32;
    public static final String DEFAULT_SECRETS_DIRECTORY = "/run/perimeter";

    private Constants() {
    }
}
