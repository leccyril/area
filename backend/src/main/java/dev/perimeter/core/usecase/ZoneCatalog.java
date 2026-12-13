package dev.perimeter.core.usecase;

import dev.perimeter.core.entity.Zone;
import dev.perimeter.core.port.ZoneStore;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.stereotype.Component;

@Component
public class ZoneCatalog {

    private final List<Zone> zones;

    public ZoneCatalog(ZoneStore zoneStore) {
        this.zones = List.copyOf(zoneStore.findAll());
    }

    public List<Zone> all() {
        return zones;
    }

    public Optional<Zone> find(String zoneId) {
        return zones.stream().filter(zone -> zone.zoneId().equals(zoneId)).findFirst();
    }

    public Set<String> zonesContaining(double lat, double lon) {
        Set<String> inside = new TreeSet<>();
        for (Zone zone : zones) {
            if (zone.contains(lat, lon)) {
                inside.add(zone.zoneId());
            }
        }
        return inside;
    }

    public boolean raisesAlerts(String zoneId) {
        return find(zoneId).map(Zone::raisesAlerts).orElse(false);
    }
}
