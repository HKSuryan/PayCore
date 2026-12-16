package com.paycore.merchant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Pins the hash format, because changing it would lock out every merchant whose key is already stored.
 */
class ApiKeyHasherTest {

    /** The published SHA-256 test value for "abc". */
    private static final String SHA_256_OF_ABC = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Test
    void hashIsLowercaseHexSha256() {
        assertThat(ApiKeyHasher.hash("abc")).isEqualTo(SHA_256_OF_ABC);
    }
}
