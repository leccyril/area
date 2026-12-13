SET LOCAL lock_timeout = '3s';
ALTER TABLE report
    DROP CONSTRAINT IF EXISTS report_source_type_present,
    DROP CONSTRAINT IF EXISTS report_source_type_known;
