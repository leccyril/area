package com.area.adapter.outbound.persistence;

import com.area.core.entity.Alert;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    // Native: the partial unique index decides, in one statement, whether an active alert already exists.
    @Query(nativeQuery = true, value = """
            INSERT INTO alert (asset_id, zone_id, status, trigger_report_id, trigger_observed_at)
            VALUES (:assetId, :zoneId, 'OPEN', :reportId, :observedAt)
            ON CONFLICT (asset_id, zone_id) WHERE status IN ('OPEN', 'CLAIMED') DO NOTHING
            RETURNING alert_id
            """)
    List<Long> openIfNoneActive(@Param("assetId") String assetId, @Param("zoneId") String zoneId,
            @Param("reportId") String reportId, @Param("observedAt") Instant observedAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Alert a WHERE a.id = :id")
    Optional<Alert> lockById(@Param("id") long id);

    List<Alert> findByIdInOrderById(Collection<Long> ids);

    @Query("SELECT a.status, count(a) FROM Alert a GROUP BY a.status")
    List<Object[]> countByStatus();
}
