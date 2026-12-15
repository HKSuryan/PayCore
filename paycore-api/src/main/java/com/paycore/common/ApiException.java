package com.paycore.common;

import org.springframework.http.HttpStatus;

/**
 * An expected failure that the client should see, such as a missing order. The message is sent to the client,
 * so it must never contain secrets or internal details.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
