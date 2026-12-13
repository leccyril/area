package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.port.IngestCounterStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcIngestCounterStore implements IngestCounterStore {

    private static final String ADD = """
            INSERT INTO ingest_counter (instance_id, received, accepted, duplicates, rejected) VALUES (?, ?, ?, ?, ?)
            ON CONFLICT (instance_id) DO UPDATE SET
                received = ingest_counter.received + EXCLUDED.received,
                accepted = ingest_counter.accepted + EXCLUDED.accepted,
                duplicates = ingest_counter.duplicates + EXCLUDED.duplicates,
                rejected = ingest_counter.rejected + EXCLUDED.rejected
            """;

    private static final String TOTALS = """
            SELECT coalesce(sum(received), 0), coalesce(sum(accepted), 0),
                   coalesce(sum(duplicates), 0), coalesce(sum(rejected), 0)
            FROM ingest_counter
            """;

    private final JdbcTemplate jdbc;

    public JdbcIngestCounterStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(String instanceId, int received, int accepted, int duplicates, int rejected) {
        jdbc.update(ADD, instanceId, received, accepted, duplicates, rejected);
    }

    @Override
    public Totals totals() {
        return jdbc.queryForObject(TOTALS,
                (row, index) -> new Totals(row.getLong(1), row.getLong(2), row.getLong(3), row.getLong(4)));
    }
}
