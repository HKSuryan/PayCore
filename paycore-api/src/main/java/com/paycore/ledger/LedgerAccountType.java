package com.paycore.ledger;

/**
 * What a ledger account represents for PayCore: something it is owed, something it owes, or money it earned.
 */
public enum LedgerAccountType {
    ASSET,
    LIABILITY,
    REVENUE
}
