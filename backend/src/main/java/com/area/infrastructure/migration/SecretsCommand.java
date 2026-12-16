package com.area.infrastructure.migration;

import static com.area.common.Constants.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;

public final class SecretsCommand {

    private SecretsCommand() {
    }

    public static void run(Map<String, String> environment) throws IOException {
        var directory = Path.of(environment.getOrDefault("SECRETS_DIR", DEFAULT_SECRETS_DIRECTORY));
        var random = new SecureRandom();
        var created = 0;
        for (var name : SECRET_FILES) {
            var file = directory.resolve(name);
            if (Files.notExists(file)) {
                var secret = new byte[GENERATED_SECRET_BYTES];
                random.nextBytes(secret);
                Files.writeString(file, HexFormat.of().formatHex(secret));
                created++;
            }
        }
        System.out.println("{\"message\":\"deployment secrets ready\",\"created\":" + created + "}");
    }
}
