package com.paycore.payment;

import com.paycore.common.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One attempt by a customer to pay an order. Its status only changes through {@link #transitionTo}, which
 * enforces the rules in {@link PaymentStatus}. Refunds are mapped when the refund feature is built.
 */
@Entity
@Table(name = "payments")
public class Payment {

    private static final int CURRENCY_CODE_LENGTH = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID orderId;
    private UUID merchantId;

    @Column(name = "amount")
    private long amountPaise;

    // The column is fixed-length CHAR(3), which Hibernate would otherwise expect as VARCHAR
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = CURRENCY_CODE_LENGTH)
    private String currency;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    private PaymentMethod method;

    private String bankReference;
    private String failureReason;

    @Version
    private long version;

    private Instant createdAt;
    private Instant updatedAt;

    /** Required by JPA. */
    protected Payment() {
    }

    private Payment(UUID orderId, UUID merchantId, Money amount, PaymentMethod method, Instant createdAt) {
        this.orderId = orderId;
        this.merchantId = merchantId;
        this.amountPaise = amount.paise();
        this.currency = amount.currency();
        this.status = PaymentStatus.CREATED;
        this.method = method;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    /**
     * Every payment starts as CREATED, before the bank has been asked.
     */
    public static Payment create(UUID orderId, UUID merchantId, Money amount, PaymentMethod method, Instant now) {
        if (amount.paise() <= 0) {
            throw new IllegalArgumentException("A payment amount must be positive, was " + amount.paise());
        }
        return new Payment(orderId, merchantId, amount, method, now);
    }

    /**
     * Moves the payment to {@code next}, or throws {@link InvalidStateTransitionException} if its current status
     * does not allow that move.
     */
    public void transitionTo(PaymentStatus next, Instant now) {
        if (!status.canTransitionTo(next)) {
            throw new InvalidStateTransitionException(status, next);
        }
        status = next;
        updatedAt = now;
    }

    /**
     * Records the bank's approval. The bank reference is what reconciliation matches against the bank's records.
     */
    public void authorize(String bankReference, Instant now) {
        transitionTo(PaymentStatus.AUTHORIZED, now);
        this.bankReference = bankReference;
    }

    /**
     * Records why the payment failed, such as a decline from the bank or no usable answer from it.
     */
    public void fail(String failureReason, Instant now) {
        transitionTo(PaymentStatus.FAILED, now);
        this.failureReason = failureReason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public UUID getMerchantId() {
        return merchantId;
    }

    public Money getAmount() {
        return new Money(amountPaise, currency);
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    /** Empty until the bank approves the payment. */
    public Optional<String> getBankReference() {
        return Optional.ofNullable(bankReference);
    }

    /** Empty unless the payment failed. */
    public Optional<String> getFailureReason() {
        return Optional.ofNullable(failureReason);
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
