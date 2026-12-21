package com.paycore.payment.bank;

/**
 * The bank's answer to an authorization: approved or declined, and nothing else. Being sealed, a switch over it
 * must handle both cases, and the compiler reports any case that is missed.
 */
public sealed interface BankDecision {

    /**
     * The money is held. The bank reference is kept for reconciliation with the bank's records.
     */
    record Approved(String bankReference) implements BankDecision {
    }

    /**
     * The bank refused, for example for insufficient funds.
     */
    record Declined(String reason) implements BankDecision {
    }
}
