package com.paycore.merchant;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Creates the random secrets given to merchants. Uses SecureRandom because the output of an ordinary Random
 * can be predicted.
 */
@Component
public class SecretGenerator {

    static final String API_KEY_PREFIX = "pk_live_";
    static final String WEBHOOK_SECRET_PREFIX = "whsec_";

    private static final String BASE62_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";

    /** 43 Base62 characters carry 256 bits of randomness, the same as 32 random bytes. */
    private static final int RANDOM_PART_LENGTH = 43;

    private final SecureRandom secureRandom = new SecureRandom();

    public String generateApiKey() {
        return API_KEY_PREFIX + generateRandomPart();
    }

    public String generateWebhookSecret() {
        return WEBHOOK_SECRET_PREFIX + generateRandomPart();
    }

    private String generateRandomPart() {
        StringBuilder randomPart = new StringBuilder(RANDOM_PART_LENGTH);
        for (int position = 0; position < RANDOM_PART_LENGTH; position++) {
            randomPart.append(BASE62_ALPHABET.charAt(secureRandom.nextInt(BASE62_ALPHABET.length())));
        }
        return randomPart.toString();
    }
}
