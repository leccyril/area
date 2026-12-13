package dev.perimeter.core.entity;

public record Stats(long received, long accepted, long duplicates, long rejected, long assets, AlertCounts alerts) {

    public record AlertCounts(long open, long claimed, long resolved) {
    }
}
