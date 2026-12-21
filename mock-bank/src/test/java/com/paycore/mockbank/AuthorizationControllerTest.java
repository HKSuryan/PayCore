package com.paycore.mockbank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks each outcome the mock bank can be asked for. TIMEOUT hangs for only a fraction of a second here, so the
 * test stays fast.
 */
@WebMvcTest(
        controllers = AuthorizationController.class,
        properties = "mock-bank.hang-duration=" + AuthorizationControllerTest.HANG_MILLIS + "ms")
@Import(OutcomePicker.class)
@EnableConfigurationProperties(MockBankProperties.class)
class AuthorizationControllerTest {

    static final long HANG_MILLIS = 200;

    private final MockMvc mockMvc;

    @Autowired
    AuthorizationControllerTest(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Test
    void successIsApprovedWithBankReference() throws Exception {
        authorize("SUCCESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.bankReference").value(startsWith("bank_")));
    }

    @Test
    void declineIsDeclinedWithReason() throws Exception {
        authorize("DECLINE")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.declineReason").value(AuthorizationController.INSUFFICIENT_FUNDS));
    }

    @Test
    void timeoutHangsThenApproves() throws Exception {
        // When
        long startNanos = System.nanoTime();
        ResultActions result = authorize("TIMEOUT");
        Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);

        // Then
        result.andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(elapsed).isGreaterThanOrEqualTo(Duration.ofMillis(HANG_MILLIS));
    }

    @Test
    void invalidRequestIsRejected() throws Exception {
        mockMvc.perform(post("/authorizations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amountPaise\": -1, \"currency\": \"RUPEE\"}"))
                .andExpect(status().isBadRequest());
    }

    private ResultActions authorize(String simulate) throws Exception {
        String body = """
                {"reference": "6f1c2a52-0d7e-4c55-9a3c-3f0e0c1b7a11", "amountPaise": 49900, "currency": "INR",
                 "method": "CARD", "simulate": "%s"}""".formatted(simulate);
        return mockMvc.perform(post("/authorizations").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
