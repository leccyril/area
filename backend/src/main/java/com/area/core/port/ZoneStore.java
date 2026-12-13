package com.area.core.port;

import com.area.core.entity.Zone;
import java.util.List;

public interface ZoneStore {

    List<Zone> findAll();
}
