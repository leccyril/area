package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ProblemCode;

final class Limits {

    private Limits() {
    }

    static int resolve(String raw, int defaultLimit, int maxLimit) {
        if (raw == null) {
            return defaultLimit;
        }
        try {
            int limit = Integer.parseInt(raw.strip());
            if (limit >= 1 && limit <= maxLimit) {
                return limit;
            }
        } catch (NumberFormatException e) {
            throw new DomainException(ProblemCode.VALIDATION_FAILED, "limit must be an integer");
        }
        throw new DomainException(ProblemCode.VALIDATION_FAILED, "limit must be between 1 and " + maxLimit);
    }
}
