package com.area.core.port;

import com.area.core.entity.Page;
import com.area.core.entity.Report;
import com.area.core.entity.SourceType;
import com.area.core.entity.TrackPoint;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface ReportStore {

    Set<String> insertNew(List<Report> reportsOrderedById);

    Page<TrackPoint> findTrack(String assetId, TrackFilter filter, int limit);

    record TrackFilter(Instant from, Instant to, SourceType sourceType) {
    }
}
