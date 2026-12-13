SET LOCAL lock_timeout = '3s';

ALTER TABLE report ALTER COLUMN source_type SET NOT NULL;
ALTER TABLE report DROP CONSTRAINT report_source_type_present;
