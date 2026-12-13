package dev.perimeter.core.port;

import dev.perimeter.core.entity.Zone;
import java.util.List;

public interface ZoneStore {

    List<Zone> findAll();
}
