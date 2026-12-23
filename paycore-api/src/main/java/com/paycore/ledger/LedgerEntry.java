package com.paycore.ledger;

import com.paycore.common.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One leg of a ledger transaction. Entries are append-only: they can only be made by
 * {@link LedgerTransaction#toEntries}, so every saved entry belongs to a balanced transaction, and Hibernate never
 * updates one.
 */
@Entity
@Immutable
@Table(name = "ledger_entries")
public class LedgerEntry {

    private static final int CURRENCY_CODE_LENGTH = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID transactionId;
    private UUID accountId;
    private UUID paymentId;

    @Convert(converter = EntryDirectionConverter.class)
    private EntryDirection direction;

    @Column(name = "amount")
    private long amountPaise;

    // The column is fixed-length CHAR(3), which Hibernate would otherwise expect as VARCHAR
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = CURRENCY_CODE_LENGTH)
    private String currency;

    private Instant createdAt;

    /** Required by JPA. */
    protected LedgerEntry() {
    }

    LedgerEntry(UUID transactionId, UUID accountId, UUID paymentId, EntryDirection direction, Money amount,
            Instant createdAt) {
        this.transactionId = transactionId;
        this.accountId = accountId;
        this.paymentId = paymentId;
        this.direction = direction;
        this.amountPaise = amount.paise();
        this.currency = amount.currency();
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public UUID getTransactionId() {
        return transactionId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    /** Empty for movements not caused by a payment. */
    public Optional<UUID> getPaymentId() {
        return Optional.ofNullable(paymentId);
    }

    public EntryDirection getDirection() {
        return direction;
    }

    public Money getAmount() {
        return new Money(amountPaise, currency);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
