package com.area.adapter.outbound.persistence;

import com.area.core.entity.Zone;
import com.area.core.port.ZoneStore;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ZoneAdapter implements ZoneStore {

    private final ZoneRepository repository;

    public ZoneAdapter(ZoneRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<Zone> findAll() {
        return repository.findAllByOrderById();
    }
}
