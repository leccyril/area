package dev.perimeter.infrastructure.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(String instanceId, String usersFile, String jwtSecretFile, Duration tokenTtl, Stream stream) {

    public record Stream(Duration flushInterval, Duration heartbeatInterval, int clientQueueSize) {
    }
}
