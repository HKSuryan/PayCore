package com.paycore.common;

import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Turns every exception thrown while handling a request into an {@link ApiError} response. The base class picks
 * the right status for Spring's own exceptions, such as 405 for a wrong HTTP method.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String UNAUTHORIZED = "UNAUTHORIZED";
    static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    static final String MALFORMED_REQUEST_BODY = "MALFORMED_REQUEST_BODY";
    static final String MISSING_HEADER = "MISSING_HEADER";
    static final String ROUTE_NOT_FOUND = "ROUTE_NOT_FOUND";

    private static final String BEARER_CHALLENGE = "Bearer";

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApiException(ApiException exception, WebRequest request) {
        ApiError error = createError(exception.getCode(), exception.getMessage(), List.of());
        return handleExceptionInternal(exception, error, new HttpHeaders(), exception.getStatus(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> handleAuthenticationException(AuthenticationException exception, WebRequest request) {
        HttpHeaders headers = new HttpHeaders();
        // The HTTP standard requires a 401 to say how to authenticate
        headers.set(HttpHeaders.WWW_AUTHENTICATE, BEARER_CHALLENGE);
        // One message for every cause, so an attacker cannot learn that a key exists but is revoked
        ApiError error = createError(UNAUTHORIZED, "API key is missing or invalid", List.of());
        return handleExceptionInternal(exception, error, headers, HttpStatus.UNAUTHORIZED, request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpectedException(Exception exception, WebRequest request) {
        return handleExceptionInternal(
                exception, null, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        List<ApiError.Detail> details = exception.getBindingResult().getAllErrors().stream()
                .map(GlobalExceptionHandler::toDetail)
                .toList();
        ApiError error = createError(VALIDATION_FAILED, "Request validation failed", details);
        return handleExceptionInternal(exception, error, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        // The parser's own message names our Java classes, so the client gets a fixed one
        ApiError error = createError(
                MALFORMED_REQUEST_BODY, "Request body must be valid JSON with only the documented fields and types",
                List.of());
        return handleExceptionInternal(exception, error, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // For example a path id that is not a UUID; the raw value is not echoed back
        String field = String.valueOf(exception.getPropertyName());
        List<ApiError.Detail> details = List.of(new ApiError.Detail(field, "has the wrong format"));
        ApiError error = createError(VALIDATION_FAILED, "Request validation failed", details);
        return handleExceptionInternal(exception, error, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleServletRequestBindingException(
            ServletRequestBindingException exception, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        if (!(exception instanceof MissingRequestHeaderException missingHeader)) {
            return handleExceptionInternal(exception, null, headers, status, request);
        }
        String message = "Required header '%s' is missing".formatted(missingHeader.getHeaderName());
        ApiError error = createError(MISSING_HEADER, message, List.of());
        return handleExceptionInternal(exception, error, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(
            NoResourceFoundException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ApiError error = createError(ROUTE_NOT_FOUND, "No such route", List.of());
        return handleExceptionInternal(exception, error, headers, status, request);
    }

    /**
     * Every handler above, and every one in the base class, ends here. That makes it the one place that can
     * guarantee the ApiError shape and that no server error goes unlogged.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("Request failed status={}", status.value(), exception);
        }
        ApiError error = body instanceof ApiError apiError ? apiError : createGenericError(status);
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.addAll(headers);
        // Without a fixed type, a client that does not accept JSON would get an empty response instead of the error
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(exception, error, jsonHeaders, status, request);
    }

    private ApiError createGenericError(HttpStatusCode statusCode) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        return createError(status.name(), status.getReasonPhrase(), List.of());
    }

    private ApiError createError(String code, String message, List<ApiError.Detail> details) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        return new ApiError(code, message, requestId, clock.instant(), details);
    }

    private static ApiError.Detail toDetail(ObjectError error) {
        String field = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
        return new ApiError.Detail(field, error.getDefaultMessage());
    }
}
