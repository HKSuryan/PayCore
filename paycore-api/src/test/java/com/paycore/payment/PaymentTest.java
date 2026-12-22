package com.paycore.payment;

import static com.paycore.payment.PaymentStatus.AUTHORIZED;
import static com.paycore.payment.PaymentStatus.CAPTURED;
import static com.paycore.payment.PaymentStatus.CREATED;
import static com.paycore.payment.PaymentStatus.FAILED;
import static com.paycore.payment.PaymentStatus.PARTIALLY_REFUNDED;
import static com.paycore.payment.PaymentStatus.REFUNDED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paycore.common.ApiException;
import com.paycore.common.Money;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/**
 * Checks that a payment changes status only through the rules in PaymentStatus. Which pairs are allowed is
 * covered by PaymentStatusTest; these tests check that Payment applies those rules.
 */
class PaymentTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-21T10:00:00Z");
    private static final Instant LATER = CREATED_AT.plusSeconds(30);

    @Test
    void newPaymentStartsAsCreated() {
        Payment payment = newPayment();

        assertThat(payment.getStatus()).isEqualTo(CREATED);
        assertThat(payment.getUpdatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void transitionToAllowedStatusUpdatesStatusAndTime() {
        // Given
        Payment payment = newPayment();

        // When
        payment.transitionTo(AUTHORIZED, LATER);

        // Then
        assertThat(payment.getStatus()).isEqualTo(AUTHORIZED);
        assertThat(payment.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void transitionToForbiddenStatusThrowsAndKeepsStatus() {
        // Given
        Payment payment = newPayment();

        // When / Then: money cannot be captured before the bank has authorized it
        assertThatThrownBy(() -> payment.transitionTo(CAPTURED, LATER))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessage("A payment cannot move from CREATED to CAPTURED")
                .satisfies(exception -> {
                    ApiException apiException = (ApiException) exception;
                    assertThat(apiException.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(apiException.getCode()).isEqualTo("INVALID_STATE_TRANSITION");
                });
        assertThat(payment.getStatus()).isEqualTo(CREATED);
        assertThat(payment.getUpdatedAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void paymentCanGoFromCreatedToFullyRefunded() {
        // Given
        Payment payment = newPayment();

        // When
        payment.transitionTo(AUTHORIZED, LATER);
        payment.transitionTo(CAPTURED, LATER);
        payment.transitionTo(PARTIALLY_REFUNDED, LATER);
        payment.transitionTo(PARTIALLY_REFUNDED, LATER);
        payment.transitionTo(REFUNDED, LATER);

        // Then
        assertThat(payment.getStatus()).isEqualTo(REFUNDED);
    }

    @Test
    void authorizeRecordsBankReference() {
        // Given
        Payment payment = newPayment();

        // When
        payment.authorize("bank_123", LATER);

        // Then
        assertThat(payment.getStatus()).isEqualTo(AUTHORIZED);
        assertThat(payment.getBankReference()).contains("bank_123");
        assertThat(payment.getFailureReason()).isEmpty();
    }

    @Test
    void failRecordsReason() {
        // Given
        Payment payment = newPayment();

        // When
        payment.fail("INSUFFICIENT_FUNDS", LATER);

        // Then
        assertThat(payment.getStatus()).isEqualTo(FAILED);
        assertThat(payment.getFailureReason()).contains("INSUFFICIENT_FUNDS");
        assertThat(payment.getBankReference()).isEmpty();
    }

    @Test
    void failedPaymentCannotBeAuthorizedLater() {
        // Given: for example the bank's late approval arriving after we gave up
        Payment payment = newPayment();
        payment.fail("BANK_UNAVAILABLE", LATER);

        // When / Then
        assertThatThrownBy(() -> payment.authorize("bank_123", LATER))
                .isInstanceOf(InvalidStateTransitionException.class);
        assertThat(payment.getBankReference()).isEmpty();
    }

    @Test
    void paymentAmountMustBePositive() {
        assertThatThrownBy(() -> Payment.create(
                UUID.randomUUID(), UUID.randomUUID(), Money.inr(0), PaymentMethod.CARD, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Payment newPayment() {
        return Payment.create(UUID.randomUUID(), UUID.randomUUID(), Money.inr(49_900), PaymentMethod.CARD, CREATED_AT);
    }
}
