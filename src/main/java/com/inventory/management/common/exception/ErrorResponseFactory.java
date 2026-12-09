package com.inventory.management.common.exception;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.List;

@Component
public class ErrorResponseFactory {

    private final Clock clock;

    public ErrorResponseFactory(Clock clock) {
        this.clock = clock;
    }

    public ErrorResponse create(HttpStatus status, String code, String message, String path) {
        return create(status, code, message, path, null, null);
    }

    public ErrorResponse create(HttpStatus status, String code, String message, String path,
                                List<ErrorResponse.FieldViolation> violations, List<?> details) {
        return new ErrorResponse(clock.instant(), status.value(), status.getReasonPhrase(), code, message, path,
                violations, details);
    }
}
