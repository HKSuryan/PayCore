package com.paycore.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checks that each kind of failure reaches the client with the right status and in the ApiError shape.
 * Security is left out because it has its own tests.
 */
@WebMvcTest(
        controllers = GlobalExceptionHandlerTest.FailingController.class,
        excludeAutoConfiguration = SecurityAutoConfiguration.class)
@Import({GlobalExceptionHandlerTest.FailingController.class, GlobalExceptionHandlerTest.FixedClockConfiguration.class})
class GlobalExceptionHandlerTest {

    private static final String FIXED_TIME = "2026-01-01T10:00:00Z";
    private static final String REQUEST_ID = "test-request";
    private static final String INTERNAL_DETAIL = "password=hunter2";

    private final MockMvc mockMvc;

    @Autowired
    GlobalExceptionHandlerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void apiExceptionIsReturnedInFullErrorShape() throws Exception {
        mockMvc.perform(get("/test/api-exception").header(RequestIdFilter.REQUEST_ID_HEADER, REQUEST_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ORDER_ALREADY_PAID"))
                .andExpect(jsonPath("$.message").value("Order is already paid"))
                .andExpect(jsonPath("$.requestId").value(REQUEST_ID))
                .andExpect(jsonPath("$.timestamp").value(FIXED_TIME))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void invalidFieldIsNamedInDetails() throws Exception {
        mockMvc.perform(post("/test/amounts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountPaise\": -1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalExceptionHandler.VALIDATION_FAILED))
                .andExpect(jsonPath("$.details[0].field").value("amountPaise"))
                .andExpect(jsonPath("$.details[0].issue").value("must be greater than 0"));
    }

    @Test
    void malformedJsonReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/test/amounts").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalExceptionHandler.MALFORMED_REQUEST_BODY));
    }

    @Test
    void missingHeaderIsNamedInMessage() throws Exception {
        mockMvc.perform(get("/test/required-header"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(GlobalExceptionHandler.MISSING_HEADER))
                .andExpect(jsonPath("$.message").value("Required header 'Idempotency-Key' is missing"));
    }

    @Test
    void unknownRouteReturnsNotFound() throws Exception {
        mockMvc.perform(get("/v1/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(GlobalExceptionHandler.ROUTE_NOT_FOUND));
    }

    @Test
    void wrongHttpMethodKeepsItsOwnStatus() throws Exception {
        mockMvc.perform(get("/test/amounts"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unexpectedExceptionHidesInternalDetails() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(content().string(not(containsString(INTERNAL_DETAIL))));
    }

    /**
     * Fails in each way that the handler must translate.
     */
    @RestController
    static class FailingController {

        @GetMapping("/test/api-exception")
        void throwApiException() {
            throw new ApiException(HttpStatus.CONFLICT, "ORDER_ALREADY_PAID", "Order is already paid");
        }

        @PostMapping("/test/amounts")
        void acceptAmount(@Valid @RequestBody AmountRequest request) {
        }

        @GetMapping("/test/required-header")
        void requireHeader(@RequestHeader("Idempotency-Key") String idempotencyKey) {
        }

        @GetMapping("/test/unexpected")
        void throwUnexpectedException() {
            throw new IllegalStateException(INTERNAL_DETAIL);
        }
    }

    record AmountRequest(@Positive long amountPaise) {
    }

    /**
     * Stops time so that the error timestamp can be asserted exactly.
     */
    @TestConfiguration
    static class FixedClockConfiguration {

        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse(FIXED_TIME), ZoneOffset.UTC);
        }
    }
}
