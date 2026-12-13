package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.AssetPosition;
import dev.perimeter.core.entity.BoundingBox;
import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.Page;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.entity.SourceType;
import dev.perimeter.core.entity.TrackPoint;
import dev.perimeter.core.port.ReportStore;
import dev.perimeter.core.usecase.AssetQueryUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssetController {

    private static final int DEFAULT_ASSETS = 1000;
    private static final int MAX_ASSETS = 5000;
    private static final int DEFAULT_TRACK = 500;
    private static final int MAX_TRACK = 5000;
    private static final int BBOX_PARTS = 4;
    private static final double MAX_LAT = 90.0;
    private static final double MAX_LON = 180.0;

    private final AssetQueryUseCase assets;

    public AssetController(AssetQueryUseCase assets) {
        this.assets = assets;
    }

    @GetMapping("/api/v1/assets")
    public ItemsPage<AssetPositionDto> inBox(@RequestParam(required = false) String bbox,
            @RequestParam(required = false) String limit) {
        Page<AssetPosition> page = assets.inBox(parseBox(bbox), Limits.resolve(limit, DEFAULT_ASSETS, MAX_ASSETS));
        return new ItemsPage<>(page.items().stream().map(AssetPositionDto::of).toList(), page.truncated());
    }

    @GetMapping("/api/v1/assets/{assetId}")
    public AssetPositionDto current(@PathVariable String assetId) {
        return AssetPositionDto.of(assets.current(assetId));
    }

    @GetMapping("/api/v1/assets/{assetId}/track")
    public ItemsPage<TrackPointDto> track(@PathVariable String assetId,
            @RequestParam(required = false) String from, @RequestParam(required = false) String to,
            @RequestParam(required = false) String sourceType, @RequestParam(required = false) String limit) {
        ReportStore.TrackFilter filter = new ReportStore.TrackFilter(
                ApiTime.parseOptional("from", from), ApiTime.parseOptional("to", to), parseSourceType(sourceType));
        Page<TrackPoint> page = assets.track(assetId, filter, Limits.resolve(limit, DEFAULT_TRACK, MAX_TRACK));
        return new ItemsPage<>(page.items().stream().map(TrackPointDto::of).toList(), page.truncated());
    }

    private static SourceType parseSourceType(String sourceType) {
        if (sourceType == null) {
            return null;
        }
        try {
            return SourceType.valueOf(sourceType);
        } catch (IllegalArgumentException e) {
            throw new DomainException(ProblemCode.VALIDATION_FAILED,
                    "sourceType must be SATELLITE, GROUND, MOBILE or UNKNOWN");
        }
    }

    private static BoundingBox parseBox(String bbox) {
        if (bbox == null) {
            throw invalidBox();
        }
        String[] parts = bbox.split(",", -1);
        if (parts.length != BBOX_PARTS) {
            throw invalidBox();
        }
        try {
            BoundingBox box = new BoundingBox(Double.parseDouble(parts[0].strip()), Double.parseDouble(parts[1].strip()),
                    Double.parseDouble(parts[2].strip()), Double.parseDouble(parts[3].strip()));
            if (isValid(box)) {
                return box;
            }
        } catch (NumberFormatException e) {
            throw invalidBox();
        }
        throw invalidBox();
    }

    private static boolean isValid(BoundingBox box) {
        return inRange(box.minLon(), MAX_LON) && inRange(box.maxLon(), MAX_LON)
                && inRange(box.minLat(), MAX_LAT) && inRange(box.maxLat(), MAX_LAT)
                && box.minLat() <= box.maxLat();
    }

    private static boolean inRange(double value, double bound) {
        return Double.isFinite(value) && value >= -bound && value <= bound;
    }

    private static DomainException invalidBox() {
        return new DomainException(ProblemCode.VALIDATION_FAILED,
                "bbox must be minLon,minLat,maxLon,maxLat in degrees with minLat <= maxLat");
    }

    public record ItemsPage<T>(List<T> items, boolean truncated) {
    }

    public record TrackPointDto(String reportId, String observedAt, double lat, double lon, String source,
            String sourceType) {

        static TrackPointDto of(TrackPoint point) {
            return new TrackPointDto(point.reportId(), ApiTime.format(point.observedAt()), point.lat(), point.lon(),
                    point.source(), point.sourceType().name());
        }
    }
}
