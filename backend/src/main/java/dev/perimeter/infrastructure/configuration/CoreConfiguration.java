package dev.perimeter.infrastructure.configuration;

import dev.perimeter.core.usecase.InstanceIdentity;
import dev.perimeter.infrastructure.properties.AppProperties;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
public class CoreConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    InstanceIdentity instanceIdentity(AppProperties properties) {
        return new InstanceIdentity(properties.instanceId());
    }
}
