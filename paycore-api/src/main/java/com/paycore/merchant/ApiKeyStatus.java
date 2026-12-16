package com.paycore.merchant;

/**
 * Says whether an API key may still be used. Keys are revoked rather than deleted, to keep their history.
 */
public enum ApiKeyStatus {
    ACTIVE,
    REVOKED
}
