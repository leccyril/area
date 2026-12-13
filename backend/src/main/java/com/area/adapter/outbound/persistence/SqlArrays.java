package com.area.adapter.outbound.persistence;

import java.time.Instant;
import java.util.Collection;
import java.util.function.Function;

final class SqlArrays {

    private SqlArrays() {
    }

    static <T> String[] text(Collection<T> rows, Function<T, String> value) {
        return rows.stream().map(value).toArray(String[]::new);
    }

    static <T> String[] instants(Collection<T> rows, Function<T, Instant> value) {
        return text(rows, row -> value.apply(row).toString());
    }

    static <T> Double[] numbers(Collection<T> rows, Function<T, Double> value) {
        return rows.stream().map(value).toArray(Double[]::new);
    }

    static <T> Integer[] integers(Collection<T> rows, Function<T, Integer> value) {
        return rows.stream().map(value).toArray(Integer[]::new);
    }
}
