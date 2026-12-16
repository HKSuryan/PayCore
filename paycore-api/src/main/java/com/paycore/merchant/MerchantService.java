package com.paycore.merchant;

import com.paycore.common.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signs up merchants and issues their API keys.
 */
@Service
public class MerchantService {

    static final String EMAIL_ALREADY_REGISTERED = "EMAIL_ALREADY_REGISTERED";

    private static final Logger log = LoggerFactory.getLogger(MerchantService.class);

    private final MerchantRepository merchantRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final SecretGenerator secretGenerator;
    private final Clock clock;

    public MerchantService(
            MerchantRepository merchantRepository, ApiKeyRepository apiKeyRepository,
            SecretGenerator secretGenerator, Clock clock) {
        this.merchantRepository = merchantRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.secretGenerator = secretGenerator;
        this.clock = clock;
    }

    /**
     * Saves the merchant and its key in one transaction, so a merchant can never exist without a key.
     */
    @Transactional
    public SignUpResponse signUp(SignUpRequest request) {
        Instant now = clock.instant();
        Merchant merchant = saveMerchant(request, now);
        String fullKey = secretGenerator.generateApiKey();
        ApiKey apiKey = apiKeyRepository.save(ApiKey.issue(merchant.getId(), fullKey, now));

        log.info("Merchant signed up merchantId={} keyPrefix={}", merchant.getId(), apiKey.getKeyPrefix());
        return new SignUpResponse(
                merchant.getId(), merchant.getName(), merchant.getEmail(), fullKey, merchant.getCreatedAt());
    }

    private Merchant saveMerchant(SignUpRequest request, Instant now) {
        // Without this, Asha@shop.in and asha@shop.in could sign up as two merchants
        String email = request.email().toLowerCase(Locale.ROOT);
        if (merchantRepository.existsByEmail(email)) {
            throw emailAlreadyRegistered();
        }
        Merchant merchant = new Merchant(request.name(), email, secretGenerator.generateWebhookSecret(), now);
        try {
            // Flushing now makes a violated constraint surface here instead of at commit
            return merchantRepository.saveAndFlush(merchant);
        } catch (DataIntegrityViolationException exception) {
            // Two simultaneous sign-ups can both pass the check above; the UNIQUE constraint stops the second
            throw emailAlreadyRegistered();
        }
    }

    private static ApiException emailAlreadyRegistered() {
        return new ApiException(
                HttpStatus.CONFLICT, EMAIL_ALREADY_REGISTERED, "A merchant with this email already exists");
    }
}
