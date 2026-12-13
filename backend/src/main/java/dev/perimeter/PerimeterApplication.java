package dev.perimeter;

import dev.perimeter.infrastructure.migration.MigrationCommand;
import dev.perimeter.infrastructure.migration.SecretsCommand;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PerimeterApplication {

    private static final String MIGRATE = "migrate";
    private static final String INIT_SECRETS = "init-secrets";

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        String command = args.length > 0 ? args[0] : "";
        if (MIGRATE.equals(command)) {
            MigrationCommand.run(System.getenv());
            return;
        }
        if (INIT_SECRETS.equals(command)) {
            SecretsCommand.run(System.getenv());
            return;
        }
        SpringApplication.run(PerimeterApplication.class, args);
    }
}
