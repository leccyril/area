SET LOCAL lock_timeout = '3s';

ALTER TABLE report
    ADD CONSTRAINT report_source_type_present CHECK (source_type IS NOT NULL) NOT VALID,
    ADD CONSTRAINT report_source_type_known
        CHECK (source_type IN ('SATELLITE', 'GROUND', 'MOBILE', 'UNKNOWN')) NOT VALID;
