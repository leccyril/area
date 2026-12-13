package dev.perimeter.adapter.inbound.stream;

import dev.perimeter.core.usecase.InstanceIdentity;
import dev.perimeter.infrastructure.properties.AppProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StreamController {

    private static final String HEARTBEAT = ": heartbeat\n\n";

    private final StreamHub hub;
    private final InstanceIdentity instance;
    private final long heartbeatMillis;

    public StreamController(StreamHub hub, InstanceIdentity instance, AppProperties properties) {
        this.hub = hub;
        this.instance = instance;
        this.heartbeatMillis = properties.stream().heartbeatInterval().toMillis();
    }

    @GetMapping("/api/v1/stream")
    public void stream(@AuthenticationPrincipal Jwt jwt, HttpServletResponse response) throws IOException {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        OutputStream out = response.getOutputStream();
        BlockingQueue<String> queue = hub.subscribe();
        try {
            write(out, "event: hello\ndata: {\"instance\":\"" + instance.id() + "\"}\n\n");
            pump(queue, out, jwt.getExpiresAt());
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            hub.unsubscribe(queue);
        }
    }

    private void pump(BlockingQueue<String> queue, OutputStream out, Instant tokenExpiry)
            throws IOException, InterruptedException {
        while (hub.isRunning() && Instant.now().isBefore(tokenExpiry)) {
            String event = queue.poll(heartbeatMillis, TimeUnit.MILLISECONDS);
            if (StreamHub.CLOSE.equals(event)) {
                return;
            }
            write(out, event == null ? HEARTBEAT : event);
        }
    }

    private static void write(OutputStream out, String event) throws IOException {
        out.write(event.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}
