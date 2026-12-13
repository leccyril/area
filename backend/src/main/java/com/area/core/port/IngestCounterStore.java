package com.area.core.port;

public interface IngestCounterStore {

    void add(String instanceId, int received, int accepted, int duplicates, int rejected);

    Totals totals();

    record Totals(long received, long accepted, long duplicates, long rejected) {
    }
}
