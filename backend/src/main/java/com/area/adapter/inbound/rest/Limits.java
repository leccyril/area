package com.area.adapter.inbound.rest;

import com.area.core.entity.DomainException;
import com.area.core.entity.ProblemCode;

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
