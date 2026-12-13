package dev.perimeter.core.entity;

import java.util.List;

public record Page<T>(List<T> items, boolean truncated) {

    public static <T> Page<T> ofOverfetched(List<T> rows, int limit) {
        boolean truncated = rows.size() > limit;
        return new Page<>(truncated ? List.copyOf(rows.subList(0, limit)) : rows, truncated);
    }
}
