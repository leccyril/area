SET LOCAL lock_timeout = '3s';
ALTER TABLE report ALTER COLUMN source_type DROP NOT NULL;
