SET LOCAL lock_timeout = '3s';

CREATE FUNCTION report_source_type(source text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN CASE
        WHEN source LIKE 'SAT%' THEN 'SATELLITE'
        WHEN source LIKE 'GND%' THEN 'GROUND'
        WHEN source LIKE 'MOB%' THEN 'MOBILE'
        ELSE 'UNKNOWN'
    END;

ALTER TABLE report ADD COLUMN source_type text;

CREATE FUNCTION fill_report_source_type() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    NEW.source_type := report_source_type(NEW.source);
    RETURN NEW;
END;
$$;

CREATE TRIGGER report_source_type_for_old_writers
    BEFORE INSERT ON report
    FOR EACH ROW WHEN (NEW.source_type IS NULL)
    EXECUTE FUNCTION fill_report_source_type();
