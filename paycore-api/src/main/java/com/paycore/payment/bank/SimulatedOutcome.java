package com.paycore.payment.bank;

/**
 * The result a merchant can ask the mock bank to produce, to demonstrate each payment path. RANDOM behaves like a
 * real bank: usually approved, sometimes declined, occasionally too slow.
 */
public enum SimulatedOutcome {
    RANDOM,
    SUCCESS,
    DECLINE,
    TIMEOUT
}
