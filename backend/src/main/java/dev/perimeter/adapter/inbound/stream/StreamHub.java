package dev.perimeter.adapter.inbound.stream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.perimeter.adapter.inbound.rest.AlertDto;
import dev.perimeter.adapter.inbound.rest.AssetPositionDto;
import dev.perimeter.core.usecase.AlertQueryUseCase;
import dev.perimeter.core.usecase.AssetQueryUseCase;
import dev.perimeter.infrastructure.properties.AppProperties;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
public class StreamHub implements SmartLifecycle {

    public static final String CLOSE = "";
    private static final Logger LOG = LoggerFactory.getLogger(StreamHub.class);
    private static final String RESYNC_EVENT = "event: resync\ndata: {}\n\n";

    private final AssetQueryUseCase assets;
    private final AlertQueryUseCase alerts;
    private final ObjectMapper mapper;
    private final AppProperties.Stream settings;
    private final Set<BlockingQueue<String>> clients = new CopyOnWriteArraySet<>();
    private final Object dirtyLock = new Object();
    private Set<String> dirtyAssets = new HashSet<>();
    private Set<Long> dirtyAlerts = new HashSet<>();
    private boolean resyncRequested;
    private ScheduledExecutorService scheduler;
    private volatile boolean running;

    public StreamHub(AssetQueryUseCase assets, AlertQueryUseCase alerts, ObjectMapper mapper, AppProperties properties) {
        this.assets = assets;
        this.alerts = alerts;
        this.mapper = mapper;
        this.settings = properties.stream();
    }

    public BlockingQueue<String> subscribe() {
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(settings.clientQueueSize());
        clients.add(queue);
        return queue;
    }

    public void unsubscribe(BlockingQueue<String> queue) {
        clients.remove(queue);
    }

    public int clientCount() {
        return clients.size();
    }

    public void positionsChanged(List<String> assetIds) {
        synchronized (dirtyLock) {
            dirtyAssets.addAll(assetIds);
        }
    }

    public void alertsChanged(List<Long> alertIds) {
        synchronized (dirtyLock) {
            dirtyAlerts.addAll(alertIds);
        }
    }

    public void requestResync() {
        synchronized (dirtyLock) {
            resyncRequested = true;
        }
    }

    @Override
    public void start() {
        running = true;
        scheduler = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().name("stream-flush").daemon().factory());
        long interval = settings.flushInterval().toMillis();
        scheduler.scheduleWithFixedDelay(this::flushSafely, interval, interval, TimeUnit.MILLISECONDS);
    }

    @Override
    public void stop() {
        running = false;
        scheduler.shutdownNow();
        clients.forEach(queue -> {
            queue.clear();
            queue.offer(CLOSE);
        });
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE;
    }

    private void flushSafely() {
        try {
            flush();
        } catch (RuntimeException e) {
            LOG.warn("Stream flush failed, asking clients to resynchronise", e);
            broadcast(RESYNC_EVENT);
        }
    }

    private void flush() {
        Set<String> assetIds;
        Set<Long> alertIds;
        boolean resync;
        synchronized (dirtyLock) {
            assetIds = dirtyAssets;
            alertIds = dirtyAlerts;
            resync = resyncRequested;
            dirtyAssets = new HashSet<>();
            dirtyAlerts = new HashSet<>();
            resyncRequested = false;
        }
        if (resync) {
            broadcast(RESYNC_EVENT);
            return;
        }
        if (clients.isEmpty()) {
            return;
        }
        if (!alertIds.isEmpty()) {
            broadcast(event("alerts", alerts.getAll(List.copyOf(alertIds)).stream().map(AlertDto::of).toList()));
        }
        if (!assetIds.isEmpty()) {
            broadcast(event("positions", assets.currentOf(assetIds).stream().map(AssetPositionDto::of).toList()));
        }
    }

    private String event(String name, Object payload) {
        try {
            return "event: " + name + "\ndata: " + mapper.writeValueAsString(payload) + "\n\n";
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise a stream event", e);
        }
    }

    private void broadcast(String event) {
        for (BlockingQueue<String> queue : clients) {
            if (!queue.offer(event)) {
                queue.clear();
                queue.offer(RESYNC_EVENT);
            }
        }
    }
}
