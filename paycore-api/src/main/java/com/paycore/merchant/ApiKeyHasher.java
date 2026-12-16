package com.paycore.merchant;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hashes API keys for storage and lookup. A fast, unsalted hash is safe here because the keys are too random
 * to guess, and lookup needs the same key to give the same hash every time.
 */
final class ApiKeyHasher {

    private static final String HASH_ALGORITHM = "SHA-256";

    private ApiKeyHasher() {
    }

    static String hash(String apiKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            return HexFormat.of().formatHex(digest.digest(apiKey.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            // Every Java runtime must ship SHA-256, so callers have nothing useful to handle
            throw new IllegalStateException(HASH_ALGORITHM + " is unavailable", exception);
        }
    }
}
