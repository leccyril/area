package com.area.adapter.outbound.persistence;

import com.area.core.entity.AuditEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findByAlertIdOrderById(Long alertId);
}
