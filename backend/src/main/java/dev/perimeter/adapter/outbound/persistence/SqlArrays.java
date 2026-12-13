package dev.perimeter.adapter.outbound.persistence;

import java.sql.Array;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Collection;
import java.util.function.Function;

final class SqlArrays {

    private SqlArrays() {
    }

    static <T> Array text(Connection connection, Collection<T> rows, Function<T, String> value) throws SQLException {
        return connection.createArrayOf("text", rows.stream().map(value).toArray(String[]::new));
    }

    static <T> Array instants(Connection connection, Collection<T> rows, Function<T, Instant> value) throws SQLException {
        return text(connection, rows, row -> value.apply(row).toString());
    }

    static <T> Array numbers(Connection connection, Collection<T> rows, Function<T, Double> value) throws SQLException {
        return connection.createArrayOf("float8", rows.stream().map(value).toArray(Double[]::new));
    }
}
