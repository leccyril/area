package com.area.adapter.outbound.persistence;

import com.area.core.entity.ParsedLine;
import com.area.core.entity.RejectedLine;
import com.area.core.port.RejectionStore;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

@Component
public class RejectionAdapter implements RejectionStore {

    private final RejectedLineRepository repository;

    public RejectionAdapter(RejectedLineRepository repository) {
        this.repository = repository;
    }

    @Override
    public void save(String requestId, List<ParsedLine.Rejected> rejections) {
        if (rejections.isEmpty()) {
            return;
        }
        repository.insertAll(requestId,
                SqlArrays.integers(rejections, ParsedLine.Rejected::line),
                SqlArrays.text(rejections, rejection -> rejection.code().name()),
                SqlArrays.text(rejections, ParsedLine.Rejected::detail),
                SqlArrays.text(rejections, ParsedLine.Rejected::raw),
                SqlArrays.integers(rejections, rejection -> rejection.raw().length()));
    }

    @Override
    public List<RejectedLine> findPage(long beforeId, int limit) {
        return repository.findByIdLessThanOrderByIdDesc(beforeId, Limit.of(limit));
    }
}
