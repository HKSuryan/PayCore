package com.paycore.merchant;

import java.time.Instant;
import java.util.UUID;

/**
 * The new merchant and its API key. This is the only time the full key is ever shown.
 */
public record SignUpResponse(UUID id, String name, String email, String apiKey, Instant createdAt) {

    /** A record prints every field by default, which would leak the key if this object were ever logged. */
    @Override
    public String toString() {
        return "SignUpResponse[id=%s, apiKey=hidden]".formatted(id);
    }
}
