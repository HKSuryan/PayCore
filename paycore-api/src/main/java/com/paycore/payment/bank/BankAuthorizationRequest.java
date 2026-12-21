package com.paycore.payment.bank;

import com.paycore.common.Money;
import com.paycore.payment.PaymentMethod;
import java.util.UUID;

/**
 * What PayCore tells the bank about a payment it wants authorized.
 *
 * @param paymentId our id for the payment, so the bank's records can be matched to ours
 * @param simulatedOutcome the result to ask the mock bank for, or RANDOM to let it choose
 */
public record BankAuthorizationRequest(
        UUID paymentId, Money amount, PaymentMethod method, SimulatedOutcome simulatedOutcome) {
}
