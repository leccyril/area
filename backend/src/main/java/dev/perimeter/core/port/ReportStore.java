package dev.perimeter.core.port;

import dev.perimeter.core.entity.Page;
import dev.perimeter.core.entity.Report;
import dev.perimeter.core.entity.SourceType;
import dev.perimeter.core.entity.TrackPoint;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface ReportStore {

    Set<String> insertNew(List<Report> reportsOrderedById);

    Page<TrackPoint> findTrack(String assetId, TrackFilter filter, int limit);

    record TrackFilter(Instant from, Instant to, SourceType sourceType) {
    }
}
