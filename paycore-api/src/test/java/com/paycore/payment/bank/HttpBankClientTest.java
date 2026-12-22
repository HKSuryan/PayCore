package com.paycore.payment.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import com.paycore.common.Money;
import com.paycore.payment.PaymentMethod;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;

/**
 * Checks the bank client against a real HTTP server started inside the test, so real network timeouts and real
 * JSON are exercised. The server is the one built into the JDK, which avoids an extra test library.
 */
class HttpBankClientTest {

    private static final Duration READ_TIMEOUT = Duration.ofMillis(300);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(1);
    private static final UUID PAYMENT_ID = UUID.fromString("6f1c2a52-0d7e-4c55-9a3c-3f0e0c1b7a11");

    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final CountDownLatch releaseHungRequests = new CountDownLatch(1);
    private HttpServer bank;

    @BeforeEach
    void startBank() throws IOException {
        bank = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        bank.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        bank.start();
    }

    @AfterEach
    void stopBank() {
        releaseHungRequests.countDown();
        bank.stop(0);
    }

    @Test
    void approvalBecomesApprovedDecision() {
        // Given: an extra field the client does not know about must not break reading the answer
        bankAnswers(200, "{\"status\": \"APPROVED\", \"bankReference\": \"bank_123\", \"newField\": 1}");

        // When
        BankDecision decision = clientFor(bankUrl()).authorize(request(SimulatedOutcome.RANDOM));

        // Then
        assertThat(decision).isEqualTo(new BankDecision.Approved("bank_123"));
    }

    @Test
    void requestTellsBankAboutPaymentAndLeavesRandomChoiceToIt() {
        // Given
        bankAnswers(200, "{\"status\": \"APPROVED\", \"bankReference\": \"bank_123\"}");

        // When
        clientFor(bankUrl()).authorize(request(SimulatedOutcome.RANDOM));

        // Then
        String body = receivedBody.get();
        assertThat(JsonPath.<String>read(body, "$.reference")).isEqualTo(PAYMENT_ID.toString());
        assertThat(JsonPath.<Integer>read(body, "$.amountPaise")).isEqualTo(49_900);
        assertThat(JsonPath.<String>read(body, "$.currency")).isEqualTo("INR");
        assertThat(JsonPath.<String>read(body, "$.method")).isEqualTo("CARD");
        assertThat(body).doesNotContain("simulate");
    }

    @Test
    void declineBecomesDeclinedDecisionAndSendsRequestedOutcome() {
        // Given
        bankAnswers(200, "{\"status\": \"DECLINED\", \"declineReason\": \"INSUFFICIENT_FUNDS\"}");

        // When
        BankDecision decision = clientFor(bankUrl()).authorize(request(SimulatedOutcome.DECLINE));

        // Then
        assertThat(decision).isEqualTo(new BankDecision.Declined("INSUFFICIENT_FUNDS"));
        assertThat(JsonPath.<String>read(receivedBody.get(), "$.simulate")).isEqualTo("DECLINE");
    }

    @Test
    void declineWithoutReasonStillRecordsOne() {
        bankAnswers(200, "{\"status\": \"DECLINED\"}");

        BankDecision decision = clientFor(bankUrl()).authorize(request(SimulatedOutcome.DECLINE));

        assertThat(decision).isEqualTo(new BankDecision.Declined(HttpBankClient.UNSPECIFIED_DECLINE_REASON));
    }

    @Test
    void hungBankFailsAfterReadTimeoutInsteadOfWaitingForever() {
        // Given
        bank.createContext(HttpBankClient.AUTHORIZATIONS_PATH, exchange -> {
            awaitRelease();
            exchange.close();
        });

        // When
        long startNanos = System.nanoTime();
        Throwable failure = catchFailure(() -> clientFor(bankUrl()).authorize(request(SimulatedOutcome.TIMEOUT)));
        Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);

        // Then
        assertIsBankUnavailable(failure);
        assertThat(elapsed).isGreaterThanOrEqualTo(READ_TIMEOUT).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    void bankErrorStatusMeansBankUnavailable() {
        bankAnswers(500, "{\"error\": \"internal\"}");

        assertIsBankUnavailable(catchFailure(() -> clientFor(bankUrl()).authorize(request(SimulatedOutcome.RANDOM))));
    }

    @Test
    void unknownStatusMeansBankUnavailable() {
        bankAnswers(200, "{\"status\": \"MAYBE\"}");

        assertIsBankUnavailable(catchFailure(() -> clientFor(bankUrl()).authorize(request(SimulatedOutcome.RANDOM))));
    }

    @Test
    void approvalWithoutBankReferenceMeansBankUnavailable() {
        bankAnswers(200, "{\"status\": \"APPROVED\"}");

        assertIsBankUnavailable(catchFailure(() -> clientFor(bankUrl()).authorize(request(SimulatedOutcome.RANDOM))));
    }

    @Test
    void unreachableBankMeansBankUnavailable() {
        // Given: a port with nothing listening on it
        URI closedPort = bankUrl();
        bank.stop(0);

        // When / Then
        assertIsBankUnavailable(catchFailure(() -> clientFor(closedPort).authorize(request(SimulatedOutcome.RANDOM))));
    }

    private void bankAnswers(int status, String json) {
        bank.createContext(HttpBankClient.AUTHORIZATIONS_PATH, exchange -> {
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, status, json);
        });
    }

    private static void respond(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    private void awaitRelease() {
        try {
            releaseHungRequests.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    private URI bankUrl() {
        return URI.create("http://localhost:" + bank.getAddress().getPort());
    }

    private static HttpBankClient clientFor(URI bankUrl) {
        return HttpBankClient.create(
                RestClient.builder(), new BankClientProperties(bankUrl, CONNECT_TIMEOUT, READ_TIMEOUT));
    }

    private static BankAuthorizationRequest request(SimulatedOutcome simulatedOutcome) {
        return new BankAuthorizationRequest(PAYMENT_ID, Money.inr(49_900), PaymentMethod.CARD, simulatedOutcome);
    }

    private static Throwable catchFailure(Runnable call) {
        try {
            call.run();
        } catch (RuntimeException exception) {
            return exception;
        }
        return null;
    }

    private static void assertIsBankUnavailable(Throwable failure) {
        assertThat(failure).isInstanceOf(BankUnavailableException.class);
        BankUnavailableException bankUnavailable = (BankUnavailableException) failure;
        assertThat(bankUnavailable.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY);
        assertThat(bankUnavailable.getCode()).isEqualTo("BANK_UNAVAILABLE");
    }
}
