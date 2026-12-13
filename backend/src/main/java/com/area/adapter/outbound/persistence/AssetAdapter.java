package com.area.adapter.outbound.persistence;

import com.area.core.entity.AssetPosition;
import com.area.core.entity.BoundingBox;
import com.area.core.entity.Page;
import com.area.core.port.AssetStore;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

@Component
public class AssetAdapter implements AssetStore {

    private static final String ZONE_SEPARATOR = ",";

    private final AssetRepository assets;
    private final AssetPositionRepository positions;

    public AssetAdapter(AssetRepository assets, AssetPositionRepository positions) {
        this.assets = assets;
        this.positions = positions;
    }

    @Override
    public void registerAndLock(List<String> assetIds) {
        String[] ids = assetIds.toArray(String[]::new);
        assets.register(ids);
        assets.lockInOrder(ids);
    }

    @Override
    public Map<String, AssetPosition> findPositions(Collection<String> assetIds) {
        Map<String, AssetPosition> byId = new LinkedHashMap<>();
        if (assetIds.isEmpty()) {
            return byId;
        }
        positions.findByIdInOrderById(assetIds).forEach(position -> byId.put(position.assetId(), position));
        return byId;
    }

    @Override
    public void savePositions(List<AssetPosition> moved) {
        if (moved.isEmpty()) {
            return;
        }
        positions.upsertNewer(
                SqlArrays.text(moved, AssetPosition::assetId), SqlArrays.text(moved, AssetPosition::kind),
                SqlArrays.text(moved, AssetPosition::reportId), SqlArrays.instants(moved, AssetPosition::observedAt),
                SqlArrays.numbers(moved, AssetPosition::lat), SqlArrays.numbers(moved, AssetPosition::lon),
                SqlArrays.numbers(moved, AssetPosition::speedKn), SqlArrays.numbers(moved, AssetPosition::headingDeg),
                SqlArrays.text(moved, AssetPosition::source),
                SqlArrays.text(moved, position -> String.join(ZONE_SEPARATOR, position.insideZones())));
    }

    @Override
    public Optional<AssetPosition> findPosition(String assetId) {
        return positions.findById(assetId);
    }

    @Override
    public Page<AssetPosition> findInBox(BoundingBox box, int limit) {
        Limit overfetch = Limit.of(limit + 1);
        List<AssetPosition> rows = box.crossesAntimeridian()
                ? positions.findInBoxAcrossAntimeridian(box.minLat(), box.maxLat(), box.minLon(), box.maxLon(), overfetch)
                : positions.findInBox(box.minLat(), box.maxLat(), box.minLon(), box.maxLon(), overfetch);
        return Page.ofOverfetched(rows, limit);
    }

    @Override
    public Page<AssetPosition> findInZone(String zoneId, int limit) {
        return Page.ofOverfetched(positions.findInZone(zoneId, limit + 1), limit);
    }

    @Override
    public long count() {
        return assets.count();
    }
}
