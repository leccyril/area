package com.area.adapter.outbound.persistence;

import com.area.core.entity.AssetPosition;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssetPositionRepository extends JpaRepository<AssetPosition, String> {

    // Native: one statement per batch, and the upsert repeats the event-time comparison in SQL.
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO asset_position (asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg,
                                        source, inside_zones, updated_at)
            SELECT asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg, source,
                   string_to_array(zones, ','), now()
            FROM unnest(cast(:assetIds AS text[]), cast(:kinds AS text[]), cast(:reportIds AS text[]),
                        cast(:observedAts AS timestamptz[]), cast(:lats AS float8[]), cast(:lons AS float8[]),
                        cast(:speeds AS float8[]), cast(:headings AS float8[]), cast(:sources AS text[]),
                        cast(:zones AS text[]))
                 AS t(asset_id, kind, report_id, observed_at, lat, lon, speed_kn, heading_deg, source, zones)
            ON CONFLICT (asset_id) DO UPDATE SET
                kind = EXCLUDED.kind, report_id = EXCLUDED.report_id, observed_at = EXCLUDED.observed_at,
                lat = EXCLUDED.lat, lon = EXCLUDED.lon, speed_kn = EXCLUDED.speed_kn,
                heading_deg = EXCLUDED.heading_deg, source = EXCLUDED.source,
                inside_zones = EXCLUDED.inside_zones, updated_at = EXCLUDED.updated_at
            WHERE (asset_position.observed_at, asset_position.report_id) < (EXCLUDED.observed_at, EXCLUDED.report_id)
            """)
    void upsertNewer(@Param("assetIds") String[] assetIds, @Param("kinds") String[] kinds,
            @Param("reportIds") String[] reportIds, @Param("observedAts") String[] observedAts,
            @Param("lats") Double[] lats, @Param("lons") Double[] lons, @Param("speeds") Double[] speeds,
            @Param("headings") Double[] headings, @Param("sources") String[] sources, @Param("zones") String[] zones);

    List<AssetPosition> findByIdInOrderById(Collection<String> ids);

    @Query("""
            SELECT p FROM AssetPosition p
            WHERE p.lat BETWEEN :minLat AND :maxLat AND p.lon BETWEEN :minLon AND :maxLon
            ORDER BY p.id
            """)
    List<AssetPosition> findInBox(@Param("minLat") double minLat, @Param("maxLat") double maxLat,
            @Param("minLon") double minLon, @Param("maxLon") double maxLon, Limit limit);

    @Query("""
            SELECT p FROM AssetPosition p
            WHERE p.lat BETWEEN :minLat AND :maxLat AND (p.lon >= :minLon OR p.lon <= :maxLon)
            ORDER BY p.id
            """)
    List<AssetPosition> findInBoxAcrossAntimeridian(@Param("minLat") double minLat, @Param("maxLat") double maxLat,
            @Param("minLon") double minLon, @Param("maxLon") double maxLon, Limit limit);

    @Query(nativeQuery = true,
            value = "SELECT * FROM asset_position WHERE :zoneId = ANY(inside_zones) ORDER BY asset_id LIMIT :limit")
    List<AssetPosition> findInZone(@Param("zoneId") String zoneId, @Param("limit") int limit);
}
