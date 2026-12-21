package com.paycore.payment.bank;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

/**
 * The JSON body the mock bank expects. Kept separate from BankAuthorizationRequest so the bank's format can
 * change without touching the payment code.
 *
 * @param simulate left out of the JSON for RANDOM, which tells the bank to choose
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record MockBankAuthorizationRequest(
        UUID reference, long amountPaise, String currency, String method, String simulate) {

    static MockBankAuthorizationRequest from(BankAuthorizationRequest request) {
        SimulatedOutcome outcome = request.simulatedOutcome();
        String simulate = outcome == SimulatedOutcome.RANDOM ? null : outcome.name();
        return new MockBankAuthorizationRequest(request.paymentId(), request.amount().paise(),
                request.amount().currency(), request.method().name(), simulate);
    }
}
