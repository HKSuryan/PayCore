package com.paycore.merchant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Checks the format of generated secrets and that they do not repeat.
 */
class SecretGeneratorTest {

    private final SecretGenerator secretGenerator = new SecretGenerator();

    @Test
    void apiKeyHasLivePrefixAndBase62RandomPart() {
        assertThat(secretGenerator.generateApiKey()).matches("pk_live_[0-9A-Za-z]{43}");
    }

    @Test
    void webhookSecretHasItsOwnPrefix() {
        assertThat(secretGenerator.generateWebhookSecret()).matches("whsec_[0-9A-Za-z]{43}");
    }

    @Test
    void everyApiKeyIsDifferent() {
        assertThat(secretGenerator.generateApiKey()).isNotEqualTo(secretGenerator.generateApiKey());
    }
}
