package com.paycore.payment;

import com.paycore.payment.bank.SimulatedOutcome;
import jakarta.validation.constraints.NotNull;

/**
 * What a merchant sends to pay an order. The amount always comes from the order, never from this request, so a
 * customer can never be charged a different amount than the merchant asked for.
 *
 * @param simulate the result to ask the mock bank for; when absent, the bank decides like a real one would
 */
public record CreatePaymentRequest(@NotNull PaymentMethod method, SimulatedOutcome simulate) {

    SimulatedOutcome simulatedOutcome() {
        return simulate == null ? SimulatedOutcome.RANDOM : simulate;
    }
}
