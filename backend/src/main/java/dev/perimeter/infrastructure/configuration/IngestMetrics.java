package dev.perimeter.infrastructure.configuration;

import dev.perimeter.core.entity.BatchResult;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class IngestMetrics {

    private static final Logger LOG = LoggerFactory.getLogger(IngestMetrics.class);
    private static final String LINES = "perimeter.ingest.lines";
    private static final String OUTCOME = "outcome";
    private static final long SUMMARY_PERIOD_SECONDS = 10;

    private final Counter accepted;
    private final Counter duplicates;
    private final Counter rejected;
    private final Counter failures;
    private final Timer batches;
    private final AtomicLong linesSinceSummary = new AtomicLong();
    private final AtomicLong rejectedSinceSummary = new AtomicLong();
    private final AtomicLong failuresSinceSummary = new AtomicLong();

    public IngestMetrics(MeterRegistry registry) {
        this.accepted = registry.counter(LINES, OUTCOME, "accepted");
        this.duplicates = registry.counter(LINES, OUTCOME, "duplicate");
        this.rejected = registry.counter(LINES, OUTCOME, "rejected");
        this.failures = registry.counter("perimeter.ingest.failures");
        this.batches = registry.timer("perimeter.ingest.batch");
    }

    public BatchResult record(Supplier<BatchResult> ingest) {
        try {
            BatchResult result = batches.record(ingest);
            accepted.increment(result.accepted());
            duplicates.increment(result.duplicates());
            rejected.increment(result.rejected());
            linesSinceSummary.addAndGet(result.received());
            rejectedSinceSummary.addAndGet(result.rejected());
            return result;
        } catch (RuntimeException e) {
            failures.increment();
            failuresSinceSummary.incrementAndGet();
            throw e;
        }
    }

    @Scheduled(fixedRate = SUMMARY_PERIOD_SECONDS * 1000)
    void logSummary() {
        long lines = linesSinceSummary.getAndSet(0);
        long rejectedLines = rejectedSinceSummary.getAndSet(0);
        long failed = failuresSinceSummary.getAndSet(0);
        if (lines > 0 || failed > 0) {
            LOG.info("ingest summary: {} lines/s, {} rejected lines, {} failed batches in the last {} s",
                    lines / SUMMARY_PERIOD_SECONDS, rejectedLines, failed, SUMMARY_PERIOD_SECONDS);
        }
    }
}
