package com.area.adapter.inbound.rest;

import com.area.adapter.inbound.rest.contract.StatsDto;
import com.area.core.entity.RejectedLine;
import com.area.core.usecase.StatsUseCase;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatsController {

    private static final int DEFAULT_REJECTIONS = 100;
    private static final int MAX_REJECTIONS = 500;

    private final StatsUseCase stats;

    public StatsController(StatsUseCase stats) {
        this.stats = stats;
    }

    @GetMapping("/api/v1/stats")
    public StatsDto stats() {
        return ContractMapper.stats(stats.stats());
    }

    @GetMapping("/api/v1/rejections")
    public RejectionPage rejections(@RequestParam(required = false) String limit,
            @RequestParam(required = false) Long before) {
        int size = Limits.resolve(limit, DEFAULT_REJECTIONS, MAX_REJECTIONS);
        List<RejectedLineDto> items = stats.rejections(before == null ? Long.MAX_VALUE : before, size).stream()
                .map(RejectedLineDto::of)
                .toList();
        Long next = items.size() == size ? Long.valueOf(items.get(items.size() - 1).id()) : null;
        return new RejectionPage(items, next);
    }

    public record RejectionPage(List<RejectedLineDto> items, Long nextBefore) {
    }

    public record RejectedLineDto(String id, String receivedAt, String requestId, int line, String code, String detail,
            String raw, int rawLength) {

        static RejectedLineDto of(RejectedLine line) {
            return new RejectedLineDto(String.valueOf(line.id()), ApiTime.format(line.receivedAt()), line.requestId(),
                    line.line(), line.code().name(), line.detail(), line.raw(), line.rawLength());
        }
    }
}
