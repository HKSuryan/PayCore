package com.paycore.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.paycore.PostgresTestConfiguration;
import com.paycore.common.Money;
import com.paycore.merchant.MerchantService;
import com.paycore.merchant.SignUpRequest;
import com.paycore.merchant.SignUpResponse;
import com.paycore.order.CreateOrderRequest;
import com.paycore.order.OrderService;
import com.paycore.payment.bank.BankAuthorizationRequest;
import com.paycore.payment.bank.BankClient;
import com.paycore.payment.bank.BankDecision;
import com.paycore.payment.bank.BankUnavailableException;
import com.paycore.payment.bank.SimulatedOutcome;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Checks paying an order through the API against a real Postgres. The bank is replaced by a Mockito fake, so each
 * test decides what the bank answers and can see exactly what it was asked.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfiguration.class)
class PaymentIntegrationTest {

    private static final long ORDER_AMOUNT_PAISE = 49_900;
    private static final int SIMULTANEOUS_PAYMENTS = 8;
    private static final BankDecision APPROVED = new BankDecision.Approved("bank_ref_1");

    // A Spring test can only replace a bean through a field, so this is the one exception to constructor injection
    @MockitoBean
    private BankClient bankClient;

    private final MockMvc mockMvc;
    private final MerchantService merchantService;
    private final OrderService orderService;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    PaymentIntegrationTest(
            MockMvc mockMvc, MerchantService merchantService, OrderService orderService, JdbcTemplate jdbcTemplate) {
        this.mockMvc = mockMvc;
        this.merchantService = merchantService;
        this.orderService = orderService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void approvedPaymentIsAuthorized() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(APPROVED);

        // When / Then
        String body = pay(merchant, orderId, "{\"method\": \"CARD\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.amountPaise").value(ORDER_AMOUNT_PAISE))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.method").value("CARD"))
                .andExpect(jsonPath("$.status").value("AUTHORIZED"))
                .andExpect(jsonPath("$.failureReason").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(storedColumn(JsonPath.read(body, "$.id"), "bank_reference")).isEqualTo("bank_ref_1");
    }

    @Test
    void declinedPaymentIsCreatedAsFailedWithReason() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(new BankDecision.Declined("INSUFFICIENT_FUNDS"));

        // When / Then
        pay(merchant, orderId, "{\"method\": \"UPI\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.failureReason").value("INSUFFICIENT_FUNDS"));
    }

    @Test
    void bankWithoutAnswerGivesBadGatewayAndRecordsFailedPayment() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenThrow(new BankUnavailableException(new RuntimeException("timeout")));

        // When / Then
        pay(merchant, orderId, "{\"method\": \"CARD\"}")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("BANK_UNAVAILABLE"));
        assertThat(jdbcTemplate.queryForList(
                "SELECT status, failure_reason FROM payments WHERE order_id = ?", orderId))
                .containsExactly(Map.of("status", "FAILED", "failure_reason", "BANK_UNAVAILABLE"));
    }

    @Test
    void bankIsAskedOutsideAnyTransactionAfterPaymentIsSaved() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        AtomicReference<Boolean> transactionOpenDuringBankCall = new AtomicReference<>();
        AtomicReference<String> statusVisibleToOthers = new AtomicReference<>();
        when(bankClient.authorize(any())).thenAnswer(invocation -> {
            transactionOpenDuringBankCall.set(TransactionSynchronizationManager.isActualTransactionActive());
            // A separate connection only sees committed rows, so this proves step 1 was committed
            UUID paymentId = invocation.<BankAuthorizationRequest>getArgument(0).paymentId();
            statusVisibleToOthers.set(storedColumn(paymentId.toString(), "status"));
            return APPROVED;
        });

        // When
        pay(merchant, orderId, "{\"method\": \"CARD\"}").andExpect(status().isCreated());

        // Then
        assertThat(transactionOpenDuringBankCall.get()).isFalse();
        assertThat(statusVisibleToOthers.get()).isEqualTo("CREATED");
    }

    @Test
    void bankIsAskedForTheOrderAmountAndTheRequestedOutcome() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(APPROVED);
        ArgumentCaptor<BankAuthorizationRequest> askedBank = ArgumentCaptor.forClass(BankAuthorizationRequest.class);

        // When
        pay(merchant, orderId, "{\"method\": \"UPI\", \"simulate\": \"DECLINE\"}").andExpect(status().isCreated());

        // Then
        verify(bankClient).authorize(askedBank.capture());
        assertThat(askedBank.getValue().amount()).isEqualTo(Money.inr(ORDER_AMOUNT_PAISE));
        assertThat(askedBank.getValue().method()).isEqualTo(PaymentMethod.UPI);
        assertThat(askedBank.getValue().simulatedOutcome()).isEqualTo(SimulatedOutcome.DECLINE);
    }

    @Test
    void missingSimulateLetsTheBankDecide() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(APPROVED);
        ArgumentCaptor<BankAuthorizationRequest> askedBank = ArgumentCaptor.forClass(BankAuthorizationRequest.class);

        // When
        pay(merchant, orderId, "{\"method\": \"CARD\"}").andExpect(status().isCreated());

        // Then
        verify(bankClient).authorize(askedBank.capture());
        assertThat(askedBank.getValue().simulatedOutcome()).isEqualTo(SimulatedOutcome.RANDOM);
    }

    @Test
    void anotherMerchantsOrderLooksMissingAndBankIsNeverAsked() throws Exception {
        // Given
        UUID orderId = createOrder(signUpMerchant());

        // When / Then
        pay(signUpMerchant(), orderId, "{\"method\": \"CARD\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_FOUND"));
        verify(bankClient, never()).authorize(any());
    }

    @Test
    void orderCanBePaidAgainOnlyAfterItsPaymentFailed() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(new BankDecision.Declined("INSUFFICIENT_FUNDS"), APPROVED);

        // When / Then
        pay(merchant, orderId, "{\"method\": \"CARD\"}").andExpect(jsonPath("$.status").value("FAILED"));
        pay(merchant, orderId, "{\"method\": \"CARD\"}").andExpect(jsonPath("$.status").value("AUTHORIZED"));
        pay(merchant, orderId, "{\"method\": \"CARD\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PaymentService.PAYMENT_ALREADY_EXISTS));
    }

    @Test
    void onlyOneOfManySimultaneousPaymentsForOneOrderGoesThrough() throws Exception {
        // Given
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        when(bankClient.authorize(any())).thenReturn(APPROVED);
        Callable<Integer> payAttempt = () ->
                pay(merchant, orderId, "{\"method\": \"CARD\"}").andReturn().getResponse().getStatus();

        // When
        List<Integer> statuses = runSimultaneously(payAttempt);

        // Then
        assertThat(statuses).containsOnly(201, 409).containsOnlyOnce(201);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM payments WHERE order_id = ?", Integer.class, orderId)).isEqualTo(1);
        verify(bankClient).authorize(any());
    }

    @Test
    void orderThatIsNoLongerOpenCannotBePaid() throws Exception {
        // Given: orders become PAID or EXPIRED in later features, so the status is set directly here
        SignUpResponse merchant = signUpMerchant();
        UUID orderId = createOrder(merchant);
        jdbcTemplate.update("UPDATE orders SET status = 'EXPIRED' WHERE id = ?", orderId);

        // When / Then
        pay(merchant, orderId, "{\"method\": \"CARD\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(PaymentService.ORDER_NOT_PAYABLE));
        verify(bankClient, never()).authorize(any());
    }

    @Test
    void paymentWithoutMethodFailsValidation() throws Exception {
        pay(signUpMerchant(), UUID.randomUUID(), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("method"));
    }

    private SignUpResponse signUpMerchant() {
        return merchantService.signUp(new SignUpRequest("Test Shop", "payments-" + UUID.randomUUID() + "@shop.in"));
    }

    private UUID createOrder(SignUpResponse merchant) {
        return orderService.createOrder(merchant.id(), new CreateOrderRequest(ORDER_AMOUNT_PAISE, null)).id();
    }

    private ResultActions pay(SignUpResponse merchant, UUID orderId, String body) throws Exception {
        return mockMvc.perform(post("/v1/orders/{orderId}/payments", orderId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + merchant.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String storedColumn(String paymentId, String column) {
        return jdbcTemplate.queryForObject(
                "SELECT " + column + " FROM payments WHERE id = ?::uuid", String.class, paymentId);
    }

    private static List<Integer> runSimultaneously(Callable<Integer> attempt) throws Exception {
        List<Integer> results = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(SIMULTANEOUS_PAYMENTS)) {
            for (Future<Integer> result
                    : executor.invokeAll(Collections.nCopies(SIMULTANEOUS_PAYMENTS, attempt))) {
                results.add(result.get());
            }
        }
        return results;
    }
}
