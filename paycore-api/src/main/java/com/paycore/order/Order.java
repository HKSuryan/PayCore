package com.paycore.order;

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
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * An amount a merchant wants to collect from a customer. Customers pay orders; an order never moves money
 * by itself.
 */
@Entity
@Table(name = "orders")
public class Order {

    /** PayCore supports one currency, so it is fixed here instead of accepted from clients. */
    static final String CURRENCY = "INR";

    private static final int CURRENCY_CODE_LENGTH = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private UUID merchantId;

    @Column(name = "amount")
    private long amountPaise;

    // The column is fixed-length CHAR(3), which Hibernate would otherwise expect as VARCHAR
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = CURRENCY_CODE_LENGTH)
    private String currency;

    private String receipt;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Version
    private long version;

    private Instant createdAt;

    /** Required by JPA. */
    protected Order() {
    }

    private Order(UUID merchantId, long amountPaise, String receipt, Instant createdAt) {
        this.merchantId = merchantId;
        this.amountPaise = amountPaise;
        this.currency = CURRENCY;
        this.receipt = receipt;
        this.status = OrderStatus.CREATED;
        this.createdAt = createdAt;
    }

    /**
     * Every order starts unpaid. The amount is validated at the API edge; the database checks it again.
     */
    public static Order create(UUID merchantId, long amountPaise, String receipt, Instant createdAt) {
        return new Order(merchantId, amountPaise, receipt, createdAt);
    }

    public UUID getId() {
        return id;
    }

    public UUID getMerchantId() {
        return merchantId;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public String getCurrency() {
        return currency;
    }

    public String getReceipt() {
        return receipt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
