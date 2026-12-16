package com.area;

import static com.area.common.Constants.*;

import com.area.infrastructure.migration.BackfillCommand;
import com.area.infrastructure.migration.MigrationCommand;
import com.area.infrastructure.migration.RollbackCommand;
import com.area.infrastructure.migration.SecretsCommand;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AreaApplication {

    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        var command = args.length > 0 ? args[0] : "";
        if (MIGRATE_COMMAND.equals(command)) {
            MigrationCommand.run(System.getenv());
            return;
        }
        if (INIT_SECRETS_COMMAND.equals(command)) {
            SecretsCommand.run(System.getenv());
            return;
        }
        if (BACKFILL_COMMAND.equals(command)) {
            BackfillCommand.run(System.getenv());
            return;
        }
        if (ROLLBACK_COMMAND.equals(command) && args.length > 1) {
            RollbackCommand.run(System.getenv(), args[1]);
            return;
        }
        SpringApplication.run(AreaApplication.class, args);
    }
}
