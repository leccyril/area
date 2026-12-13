GRANT USAGE ON SCHEMA public TO ${appRole};
GRANT SELECT ON zone TO ${appRole};
GRANT SELECT, INSERT ON report, alert_audit, rejected_line TO ${appRole};
GRANT SELECT, INSERT, UPDATE ON asset, asset_position, alert, ingest_counter TO ${appRole};
