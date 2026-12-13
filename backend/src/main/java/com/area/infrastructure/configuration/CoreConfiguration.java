package com.area.infrastructure.configuration;

import com.area.core.usecase.InstanceIdentity;
import com.area.infrastructure.properties.AppProperties;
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
