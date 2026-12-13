package dev.perimeter.infrastructure.migration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

final class Settings {

    private static final String FILE_SUFFIX = "_FILE";

    private final Map<String, String> environment;

    Settings(Map<String, String> environment) {
        this.environment = environment;
    }

    String required(String name) {
        String value = optional(name, null);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " or " + name + FILE_SUFFIX + " is required");
        }
        return value;
    }

    String optional(String name, String fallback) {
        String file = environment.get(name + FILE_SUFFIX);
        if (file != null && !file.isBlank()) {
            return read(Path.of(file));
        }
        return environment.getOrDefault(name, fallback);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }
}
