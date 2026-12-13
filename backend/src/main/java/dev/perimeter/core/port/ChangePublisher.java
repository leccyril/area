package dev.perimeter.core.port;

import java.util.Collection;

public interface ChangePublisher {

    void positionsChanged(Collection<String> assetIds);

    void alertsChanged(Collection<Long> alertIds);
}
