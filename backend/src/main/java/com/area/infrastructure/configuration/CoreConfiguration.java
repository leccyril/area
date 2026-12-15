package com.area.infrastructure.configuration;

import com.area.core.entity.InstanceIdentity;
import com.area.core.service.NdjsonReader;
import com.area.core.service.ReportLineParser;
import com.area.core.service.ZoneCatalog;
import com.area.core.usecase.AlertCommand;
import com.area.core.usecase.AlertQuery;
import com.area.core.usecase.AssetQuery;
import com.area.core.usecase.IngestBatch;
import com.area.core.usecase.StatsQuery;
import com.area.infrastructure.properties.AppProperties;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@EnableConfigurationProperties(AppProperties.class)
// The core carries no Spring stereotype: its classes become beans here, wired through their constructor.
@Import({
    AlertCommand.class,
    AlertQuery.class,
    AssetQuery.class,
    IngestBatch.class,
    NdjsonReader.class,
    ReportLineParser.class,
    StatsQuery.class,
    ZoneCatalog.class
})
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
