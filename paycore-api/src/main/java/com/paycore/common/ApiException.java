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
        this(status, code, message, null);
    }

    /**
     * Keeps the underlying failure, such as a network timeout, so the server log shows what really went wrong.
     */
    public ApiException(HttpStatus status, String code, String message, Throwable cause) {
        super(message, cause);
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
