package com.area.adapter.outbound.persistence;

import com.area.core.entity.Zone;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ZoneRepository extends JpaRepository<Zone, String> {

    List<Zone> findAllByOrderById();
}
