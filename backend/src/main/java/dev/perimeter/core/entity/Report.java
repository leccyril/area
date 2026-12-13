package dev.perimeter.core.entity;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;

public record Report(
        String reportId,
        String assetId,
        Instant observedAt,
        double lat,
        double lon,
        String kind,
        Double speedKn,
        Double headingDeg,
        String source) {

    public boolean supersedes(Instant currentObservedAt, String currentReportId) {
        int byTime = observedAt.compareTo(currentObservedAt);
        if (byTime != 0) {
            return byTime > 0;
        }
        return compareBytes(reportId, currentReportId) > 0;
    }

    private static int compareBytes(String left, String right) {
        return Arrays.compareUnsigned(
                left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}
