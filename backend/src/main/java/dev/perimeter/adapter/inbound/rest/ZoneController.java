package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.AssetPosition;
import dev.perimeter.core.entity.Page;
import dev.perimeter.core.entity.Polygon;
import dev.perimeter.core.entity.Zone;
import dev.perimeter.core.usecase.AssetQueryUseCase;
import dev.perimeter.core.usecase.ZoneCatalog;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ZoneController {

    private static final int DEFAULT_ASSETS = 1000;
    private static final int MAX_ASSETS = 5000;

    private final ZoneCatalog zones;
    private final AssetQueryUseCase assets;

    public ZoneController(ZoneCatalog zones, AssetQueryUseCase assets) {
        this.zones = zones;
        this.assets = assets;
    }

    @GetMapping("/api/v1/zones")
    public ZoneListDto zones() {
        return new ZoneListDto(zones.all().stream().map(ZoneDto::of).toList());
    }

    @GetMapping("/api/v1/zones/{zoneId}/assets")
    public AssetController.ItemsPage<AssetPositionDto> assetsInZone(@PathVariable String zoneId,
            @RequestParam(required = false) String limit) {
        Page<AssetPosition> page = assets.inZone(zoneId, Limits.resolve(limit, DEFAULT_ASSETS, MAX_ASSETS));
        return new AssetController.ItemsPage<>(page.items().stream().map(AssetPositionDto::of).toList(), page.truncated());
    }

    public record ZoneListDto(List<ZoneDto> items) {
    }

    public record ZoneDto(String zoneId, String name, String zoneClass, List<List<List<double[]>>> polygons) {

        static ZoneDto of(Zone zone) {
            return new ZoneDto(zone.zoneId(), zone.name(), zone.zoneClass().name(),
                    zone.polygons().stream().map(ZoneDto::rings).toList());
        }

        private static List<List<double[]>> rings(Polygon polygon) {
            List<List<double[]>> rings = new ArrayList<>();
            rings.add(polygon.outer());
            rings.addAll(polygon.holes());
            return rings;
        }
    }
}
