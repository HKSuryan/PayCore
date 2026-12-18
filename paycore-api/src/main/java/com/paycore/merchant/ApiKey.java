package com.paycore.merchant;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * The stored record of a merchant's API key. Holds only the key's hash and prefix, so the key itself cannot
 * be recovered from it.
 */
@Entity
@Table(name = "api_keys")
public class ApiKey {

    private static final int VISIBLE_PREFIX_LENGTH = 12;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID merchantId;
    private String keyPrefix;
    private String keyHash;

    // Stored by name, because stored positions would change meaning if the enum were reordered
    @Enumerated(EnumType.STRING)
    private ApiKeyStatus status;

    private Instant createdAt;

    /** Required by JPA. */
    protected ApiKey() {
    }

    private ApiKey(UUID merchantId, String keyPrefix, String keyHash, Instant createdAt) {
        this.merchantId = merchantId;
        this.keyPrefix = keyPrefix;
        this.keyHash = keyHash;
        this.status = ApiKeyStatus.ACTIVE;
        this.createdAt = createdAt;
    }

    public static ApiKey issue(UUID merchantId, String fullKey, Instant issuedAt) {
        String keyPrefix = fullKey.substring(0, VISIBLE_PREFIX_LENGTH);
        return new ApiKey(merchantId, keyPrefix, ApiKeyHasher.hash(fullKey), issuedAt);
    }

    public UUID getMerchantId() {
        return merchantId;
    }

    public String getKeyPrefix() {
        return keyPrefix;
    }
}
