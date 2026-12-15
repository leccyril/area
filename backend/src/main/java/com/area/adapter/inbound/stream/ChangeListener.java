package com.area.adapter.inbound.stream;

import com.area.adapter.outbound.notify.ChangePublisherAdapter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class ChangeListener implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(ChangeListener.class);
    private static final int POLL_TIMEOUT_MILLIS = 1000;
    private static final long RECONNECT_DELAY_MILLIS = 1000;

    private final DataSourceProperties database;
    private final StreamHub hub;
    private volatile boolean running;
    private Thread thread;

    public ChangeListener(DataSourceProperties database, StreamHub hub) {
        this.database = database;
        this.hub = hub;
    }

    @Override
    public void start() {
        running = true;
        thread = Thread.ofPlatform().name("change-listener").daemon().start(this::listenForever);
    }

    @Override
    public void stop() {
        running = false;
        thread.interrupt();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    private void listenForever() {
        while (running) {
            try (var connection = DriverManager.getConnection(
                    database.getUrl(), database.getUsername(), database.getPassword())) {
                listen(connection);
            } catch (SQLException e) {
                if (running) {
                    LOG.warn("Change listener lost its database connection, reconnecting: {}", e.getMessage());
                    pause();
                }
            }
        }
    }

    private void listen(Connection connection) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.execute("LISTEN " + ChangePublisherAdapter.POSITIONS_CHANNEL);
            statement.execute("LISTEN " + ChangePublisherAdapter.ALERTS_CHANNEL);
        }
        hub.requestResync();
        LOG.info("Change listener connected");
        var pg = connection.unwrap(PGConnection.class);
        while (running) {
            var notifications = pg.getNotifications(POLL_TIMEOUT_MILLIS);
            if (notifications != null) {
                Arrays.stream(notifications).forEach(this::dispatch);
            }
        }
    }

    private void dispatch(PGNotification notification) {
        var ids = List.of(notification.getParameter().split(ChangePublisherAdapter.SEPARATOR));
        if (ChangePublisherAdapter.POSITIONS_CHANNEL.equals(notification.getName())) {
            hub.positionsChanged(ids);
        } else {
            hub.alertsChanged(ids.stream().map(Long::valueOf).toList());
        }
    }

    private void pause() {
        try {
            Thread.sleep(RECONNECT_DELAY_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
