package dev.perimeter.core.port;

import dev.perimeter.core.entity.ParsedLine;
import dev.perimeter.core.entity.RejectedLine;
import java.util.List;

public interface RejectionStore {

    void save(String requestId, List<ParsedLine.Rejected> rejections);

    List<RejectedLine> findPage(long beforeId, int limit);
}
