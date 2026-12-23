package com.paycore.ledger;

import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Saves and reads ledger entries. It deliberately extends the bare {@link Repository} instead of JpaRepository,
 * so there is no delete method: entries are append-only.
 */
public interface LedgerEntryRepository extends Repository<LedgerEntry, Long> {

    List<LedgerEntry> saveAll(Iterable<LedgerEntry> entries);

    List<LedgerEntry> findByTransactionIdOrderById(UUID transactionId);
}
