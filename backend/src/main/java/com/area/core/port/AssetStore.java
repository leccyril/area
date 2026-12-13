package com.area.core.port;

import com.area.core.entity.AssetPosition;
import com.area.core.entity.BoundingBox;
import com.area.core.entity.Page;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AssetStore {

    void registerAndLock(List<String> assetIdsOrdered);

    Map<String, AssetPosition> findPositions(Collection<String> assetIds);

    void savePositions(List<AssetPosition> positions);

    Optional<AssetPosition> findPosition(String assetId);

    Page<AssetPosition> findInBox(BoundingBox box, int limit);

    Page<AssetPosition> findInZone(String zoneId, int limit);

    long count();
}
