package com.paycore.common;

import java.time.Instant;
import java.util.List;

/**
 * The single JSON shape of every error response, so clients need only one way to parse errors.
 */
public record ApiError(String code, String message, String requestId, Instant timestamp, List<Detail> details) {

    public ApiError {
        details = List.copyOf(details);
    }

    /**
     * Names one invalid input field and what is wrong with it.
     */
    public record Detail(String field, String issue) {
    }
}
