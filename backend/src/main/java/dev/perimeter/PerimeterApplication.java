package dev.perimeter;

import dev.perimeter.infrastructure.migration.MigrationCommand;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PerimeterApplication {

    private static final String MIGRATE = "migrate";

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        if (args.length > 0 && MIGRATE.equals(args[0])) {
            MigrationCommand.run(System.getenv());
            return;
        }
        SpringApplication.run(PerimeterApplication.class, args);
    }
}
