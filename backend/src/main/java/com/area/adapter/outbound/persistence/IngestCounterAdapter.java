package com.area.adapter.outbound.persistence;

import com.area.core.port.IngestCounterStore;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

// Native: the counters are incremented in the database, so two instances never overwrite each other.
@Repository
public class IngestCounterAdapter implements IngestCounterStore {

    private static final String ADD = """
            INSERT INTO ingest_counter (instance_id, received, accepted, duplicates, rejected)
            VALUES (:instanceId, :received, :accepted, :duplicates, :rejected)
            ON CONFLICT (instance_id) DO UPDATE SET
                received = ingest_counter.received + EXCLUDED.received,
                accepted = ingest_counter.accepted + EXCLUDED.accepted,
                duplicates = ingest_counter.duplicates + EXCLUDED.duplicates,
                rejected = ingest_counter.rejected + EXCLUDED.rejected
            """;

    private static final String TOTALS = """
            SELECT cast(coalesce(sum(received), 0) AS bigint), cast(coalesce(sum(accepted), 0) AS bigint),
                   cast(coalesce(sum(duplicates), 0) AS bigint), cast(coalesce(sum(rejected), 0) AS bigint)
            FROM ingest_counter
            """;

    private static final int RECEIVED = 0;
    private static final int ACCEPTED = 1;
    private static final int DUPLICATES = 2;
    private static final int REJECTED = 3;

    private final EntityManager entityManager;

    public IngestCounterAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void add(String instanceId, int received, int accepted, int duplicates, int rejected) {
        entityManager.createNativeQuery(ADD)
                .setParameter("instanceId", instanceId)
                .setParameter("received", received)
                .setParameter("accepted", accepted)
                .setParameter("duplicates", duplicates)
                .setParameter("rejected", rejected)
                .executeUpdate();
    }

    @Override
    public Totals totals() {
        Object[] row = (Object[]) entityManager.createNativeQuery(TOTALS).getSingleResult();
        return new Totals(count(row[RECEIVED]), count(row[ACCEPTED]), count(row[DUPLICATES]), count(row[REJECTED]));
    }

    private static long count(Object value) {
        return ((Number) value).longValue();
    }
}
