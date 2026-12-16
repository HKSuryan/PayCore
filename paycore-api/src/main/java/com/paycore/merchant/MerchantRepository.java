package com.paycore.merchant;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and finds merchants.
 */
public interface MerchantRepository extends JpaRepository<Merchant, UUID> {

    boolean existsByEmail(String email);
}
