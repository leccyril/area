package com.area.adapter.outbound.notify;

import static com.area.common.Constants.*;

import com.area.core.port.ChangePublisher;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ChangePublisherAdapter implements ChangePublisher {

    // The channel names are shared with v1.0.0, which runs next to this version during an upgrade.

    // pg_notify returns void, which has no result mapping; selecting from it returns one plain row.
    private static final String NOTIFY = "SELECT 1 FROM pg_notify(:channel, :payload)";

    private final EntityManager entityManager;

    public ChangePublisherAdapter(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void positionsChanged(Collection<String> assetIds) {
        notifyInChunks(POSITIONS_CHANNEL, assetIds);
    }

    @Override
    public void alertsChanged(Collection<Long> alertIds) {
        notifyInChunks(ALERTS_CHANNEL, alertIds.stream().map(String::valueOf).toList());
    }

    private void notifyInChunks(String channel, Collection<String> ids) {
        for (var payload : chunk(ids)) {
            entityManager.createNativeQuery(NOTIFY, Integer.class)
                    .setParameter("channel", channel)
                    .setParameter("payload", payload)
                    .getSingleResult();
        }
    }

    private static List<String> chunk(Collection<String> ids) {
        var payloads = new ArrayList<String>();
        var current = new StringBuilder();
        for (var id : ids) {
            if (current.length() + id.length() + 1 > MAX_NOTIFY_PAYLOAD_LENGTH) {
                payloads.add(current.toString());
                current.setLength(0);
            }
            current.append(current.isEmpty() ? "" : NOTIFY_ID_SEPARATOR).append(id);
        }
        if (!current.isEmpty()) {
            payloads.add(current.toString());
        }
        return payloads;
    }
}
