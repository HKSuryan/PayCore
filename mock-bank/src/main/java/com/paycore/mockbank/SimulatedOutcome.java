package com.paycore.mockbank;

/**
 * The result a caller can ask the mock bank to produce, so each payment path can be demonstrated on demand.
 */
public enum SimulatedOutcome {
    SUCCESS,
    DECLINE,
    TIMEOUT
}
