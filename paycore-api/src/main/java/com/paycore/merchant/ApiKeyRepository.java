package com.paycore.merchant;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores API key records.
 */
public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID> {
}
