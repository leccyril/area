package dev.perimeter.adapter.outbound.notify;

import dev.perimeter.core.port.ChangePublisher;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PgChangePublisher implements ChangePublisher {

    public static final String POSITIONS_CHANNEL = "perimeter_positions";
    public static final String ALERTS_CHANNEL = "perimeter_alerts";
    public static final String SEPARATOR = ",";
    private static final int MAX_PAYLOAD_LENGTH = 7000;

    private final JdbcTemplate jdbc;

    public PgChangePublisher(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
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
        for (String payload : chunk(ids)) {
            jdbc.query("SELECT pg_notify(?, ?)", row -> { }, channel, payload);
        }
    }

    private static List<String> chunk(Collection<String> ids) {
        List<String> payloads = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String id : ids) {
            if (current.length() + id.length() + 1 > MAX_PAYLOAD_LENGTH) {
                payloads.add(current.toString());
                current.setLength(0);
            }
            current.append(current.isEmpty() ? "" : SEPARATOR).append(id);
        }
        if (!current.isEmpty()) {
            payloads.add(current.toString());
        }
        return payloads;
    }
}
