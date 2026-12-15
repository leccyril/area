package com.area.infrastructure.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

public final class SecretsCommand {

    private static final List<String> FILES = List.of("db-owner-password", "db-app-password", "jwt-secret");
    private static final int SECRET_BYTES = 32;
    private static final String DEFAULT_DIRECTORY = "/run/perimeter";

    private SecretsCommand() {
    }

    public static void run(Map<String, String> environment) throws IOException {
        var directory = Path.of(environment.getOrDefault("SECRETS_DIR", DEFAULT_DIRECTORY));
        var random = new SecureRandom();
        var created = 0;
        for (var name : FILES) {
            var file = directory.resolve(name);
            if (Files.notExists(file)) {
                var secret = new byte[SECRET_BYTES];
                random.nextBytes(secret);
                Files.writeString(file, HexFormat.of().formatHex(secret));
                created++;
            }
        }
        System.out.println("{\"message\":\"deployment secrets ready\",\"created\":" + created + "}");
    }
}
