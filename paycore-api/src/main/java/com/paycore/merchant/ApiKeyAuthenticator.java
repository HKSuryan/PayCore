package com.paycore.merchant;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds out which merchant an API key belongs to.
 */
@Service
public class ApiKeyAuthenticator {

    private final ApiKeyRepository apiKeyRepository;

    public ApiKeyAuthenticator(ApiKeyRepository apiKeyRepository) {
        this.apiKeyRepository = apiKeyRepository;
    }

    /**
     * Returns empty for unknown and revoked keys alike, so callers cannot reveal which of the two it was.
     */
    @Transactional(readOnly = true)
    public Optional<AuthenticatedMerchant> authenticate(String apiKey) {
        return apiKeyRepository.findByKeyHashAndStatus(ApiKeyHasher.hash(apiKey), ApiKeyStatus.ACTIVE)
                .map(activeKey -> new AuthenticatedMerchant(activeKey.getMerchantId()));
    }
}
