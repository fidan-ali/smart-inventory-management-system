package com.inventory.management.common.exception;

import java.time.Instant;
import java.util.List;

/**
 * Uniform error body returned by every endpoint (including security failures).
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        List<FieldViolation> violations,
        List<?> details) {

    public record FieldViolation(String field, String message) {
    }
}
