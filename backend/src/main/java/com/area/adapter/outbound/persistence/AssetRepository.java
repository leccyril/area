package com.area.adapter.outbound.persistence;

import com.area.core.entity.Asset;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetRepository extends JpaRepository<Asset, String> {

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO asset (asset_id)
            SELECT id FROM unnest(cast(:ids AS text[])) WITH ORDINALITY AS t(id, position) ORDER BY position
            ON CONFLICT (asset_id) DO NOTHING
            """)
    void register(@Param("ids") String[] ids);

    // Native: the row locks are taken in id order, so two batches never wait on each other in a cycle.
    @Query(nativeQuery = true,
            value = "SELECT asset_id FROM asset WHERE asset_id = ANY(cast(:ids AS text[])) ORDER BY asset_id FOR UPDATE")
    List<String> lockInOrder(@Param("ids") String[] ids);
}
