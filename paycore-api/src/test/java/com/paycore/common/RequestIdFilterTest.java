package com.paycore.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * Checks which request ids are accepted and that an id never outlives its request.
 */
class RequestIdFilterTest {

    private static final FilterChain EMPTY_CHAIN = (request, response) -> { };

    private final RequestIdFilter filter = new RequestIdFilter();
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void generatesRequestIdWhenClientSendsNone() throws Exception {
        // When
        filter.doFilter(request, response, EMPTY_CHAIN);

        // Then
        assertIsGeneratedId(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER));
    }

    @Test
    void keepsSafeRequestIdSentByClient() throws Exception {
        // Given
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "order-page_42");

        // When
        filter.doFilter(request, response, EMPTY_CHAIN);

        // Then
        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("order-page_42");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "has space", "forged\nlog line",
        "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    })
    void replacesUnsafeRequestIdSentByClient(String unsafeRequestId) throws Exception {
        // Given
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, unsafeRequestId);

        // When
        filter.doFilter(request, response, EMPTY_CHAIN);

        // Then
        assertIsGeneratedId(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER));
    }

    @Test
    void exposesRequestIdToLogsOnlyDuringRequest() throws Exception {
        // Given
        AtomicReference<String> requestIdDuringRequest = new AtomicReference<>();
        FilterChain capturingChain = (chainRequest, chainResponse) ->
                requestIdDuringRequest.set(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));

        // When
        filter.doFilter(request, response, capturingChain);

        // Then
        assertThat(requestIdDuringRequest.get())
                .isNotNull()
                .isEqualTo(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER));
        assertThat(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    @Test
    void clearsRequestIdWhenRequestFails() {
        // Given
        FilterChain failingChain = (chainRequest, chainResponse) -> {
            throw new ServletException("request failed");
        };

        // When / Then
        assertThatThrownBy(() -> filter.doFilter(request, response, failingChain))
                .isInstanceOf(ServletException.class);
        assertThat(MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY)).isNull();
    }

    private static void assertIsGeneratedId(String requestId) {
        assertThat(UUID.fromString(requestId)).hasToString(requestId);
    }
}
