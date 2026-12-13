CREATE TABLE zone (
    zone_id    text COLLATE "C" PRIMARY KEY,
    name       text NOT NULL,
    zone_class text NOT NULL CHECK (zone_class IN ('RESTRICTED', 'ADVISORY')),
    geometry   jsonb NOT NULL
);

CREATE TABLE report (
    report_id   text COLLATE "C" PRIMARY KEY CHECK (char_length(report_id) BETWEEN 1 AND 64),
    asset_id    text COLLATE "C" NOT NULL,
    observed_at timestamptz NOT NULL,
    lat         double precision NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lon         double precision NOT NULL CHECK (lon BETWEEN -180 AND 180),
    kind        text,
    speed_kn    double precision,
    heading_deg double precision,
    source      text,
    received_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX report_track_idx ON report (asset_id, observed_at, report_id);

CREATE TABLE asset (
    asset_id      text COLLATE "C" PRIMARY KEY CHECK (asset_id ~ '^[A-Z0-9][A-Z0-9-]{2,31}$'),
    first_seen_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE asset_position (
    asset_id     text COLLATE "C" PRIMARY KEY REFERENCES asset,
    report_id    text COLLATE "C" NOT NULL REFERENCES report,
    observed_at  timestamptz NOT NULL,
    lat          double precision NOT NULL,
    lon          double precision NOT NULL,
    kind         text,
    speed_kn     double precision,
    heading_deg  double precision,
    source       text,
    inside_zones text[] NOT NULL DEFAULT '{}',
    updated_at   timestamptz NOT NULL DEFAULT now()
) WITH (fillfactor = 50, autovacuum_vacuum_scale_factor = 0, autovacuum_vacuum_threshold = 3000);

CREATE TABLE alert (
    alert_id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    asset_id            text COLLATE "C" NOT NULL REFERENCES asset,
    zone_id             text COLLATE "C" NOT NULL REFERENCES zone,
    status              text NOT NULL CHECK (status IN ('OPEN', 'CLAIMED', 'RESOLVED')),
    opened_at           timestamptz NOT NULL DEFAULT now(),
    trigger_report_id   text COLLATE "C" NOT NULL REFERENCES report,
    trigger_observed_at timestamptz NOT NULL,
    claimed_by          text,
    claimed_at          timestamptz,
    resolved_by         text,
    resolved_at         timestamptz,
    resolution_note     text,
    CONSTRAINT alert_state_shape CHECK (
        (status = 'OPEN' AND claimed_by IS NULL AND resolved_by IS NULL)
        OR (status = 'CLAIMED' AND claimed_by IS NOT NULL AND resolved_by IS NULL)
        OR (status = 'RESOLVED' AND resolved_by IS NOT NULL AND resolution_note IS NOT NULL))
);

CREATE UNIQUE INDEX alert_one_active_idx ON alert (asset_id, zone_id) WHERE status IN ('OPEN', 'CLAIMED');
CREATE INDEX alert_status_idx ON alert (status, alert_id);
CREATE INDEX alert_asset_idx ON alert (asset_id, alert_id);
CREATE INDEX alert_zone_idx ON alert (zone_id, alert_id);

CREATE TABLE alert_audit (
    audit_id    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    alert_id    bigint NOT NULL REFERENCES alert,
    at          timestamptz NOT NULL,
    actor       text NOT NULL,
    action      text NOT NULL CHECK (action IN ('OPENED', 'CLAIMED', 'RELEASED', 'RESOLVED')),
    from_status text,
    to_status   text NOT NULL
);

CREATE INDEX alert_audit_alert_idx ON alert_audit (alert_id, audit_id);

CREATE FUNCTION forbid_audit_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'alert_audit is append-only';
END;
$$;

CREATE TRIGGER alert_audit_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON alert_audit
    FOR EACH STATEMENT EXECUTE FUNCTION forbid_audit_change();

CREATE TABLE rejected_line (
    rejected_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    received_at timestamptz NOT NULL DEFAULT now(),
    request_id  text,
    line_no     integer NOT NULL,
    code        text NOT NULL,
    detail      text,
    raw         text NOT NULL,
    raw_length  integer NOT NULL
);

CREATE TABLE ingest_counter (
    instance_id text PRIMARY KEY,
    received    bigint NOT NULL DEFAULT 0,
    accepted    bigint NOT NULL DEFAULT 0,
    duplicates  bigint NOT NULL DEFAULT 0,
    rejected    bigint NOT NULL DEFAULT 0
);
