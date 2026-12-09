package com.inventory.management.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base type for domain exceptions that map directly onto an HTTP status.
 */
@Getter
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    protected ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
