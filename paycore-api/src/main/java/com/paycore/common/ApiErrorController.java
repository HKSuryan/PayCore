package com.paycore.common;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.util.List;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers errors that happen outside Spring MVC, such as a URL rejected by security or a failure inside a filter,
 * which GlobalExceptionHandler never sees. Replaces Spring Boot's default error response, so these errors keep
 * the ApiError shape too.
 */
@RestController
public class ApiErrorController implements ErrorController {

    private static final String ERROR_PATH = "/error";

    private final Clock clock;

    public ApiErrorController(Clock clock) {
        this.clock = clock;
    }

    @RequestMapping(ERROR_PATH)
    public ResponseEntity<ApiError> handleError(HttpServletRequest request, HttpServletResponse response) {
        HttpStatus status = resolveStatus(request);
        // The request has left RequestIdFilter by now, so the id is read back from the response it set
        String requestId = response.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        ApiError error = new ApiError(status.name(), status.getReasonPhrase(), requestId, clock.instant(), List.of());
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(error);
    }

    private static HttpStatus resolveStatus(HttpServletRequest request) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        if (!(statusCode instanceof Integer code)) {
            return HttpStatus.INTERNAL_SERVER_ERROR;
        }
        HttpStatus status = HttpStatus.resolve(code);
        return status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }
}
