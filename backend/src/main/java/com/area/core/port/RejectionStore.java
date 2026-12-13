package com.area.core.port;

import com.area.core.entity.ParsedLine;
import com.area.core.entity.RejectedLine;
import java.util.List;

public interface RejectionStore {

    void save(String requestId, List<ParsedLine.Rejected> rejections);

    List<RejectedLine> findPage(long beforeId, int limit);
}
