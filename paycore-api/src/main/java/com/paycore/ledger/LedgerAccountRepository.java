package com.paycore.ledger;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Finds ledger accounts by their readable code, such as {@link LedgerAccount#FEE_REVENUE}.
 */
public interface LedgerAccountRepository extends JpaRepository<LedgerAccount, UUID> {

    Optional<LedgerAccount> findByCode(String code);
}
