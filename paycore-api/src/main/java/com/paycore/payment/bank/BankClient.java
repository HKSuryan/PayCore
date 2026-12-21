package com.paycore.payment.bank;

/**
 * Asks the bank to hold money for a payment. An interface because tests replace the real bank with a fake one.
 */
public interface BankClient {

    /**
     * Returns the bank's decision, or throws {@link BankUnavailableException} when the bank does not give a usable
     * answer in time. After that exception the outcome is unknown: the bank may still have approved the payment.
     */
    BankDecision authorize(BankAuthorizationRequest request);
}
