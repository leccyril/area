SET LOCAL lock_timeout = '3s';
DROP TRIGGER report_source_type_for_old_writers ON report;
DROP FUNCTION fill_report_source_type();
ALTER TABLE report DROP COLUMN source_type;
DROP FUNCTION report_source_type(text);
