package com.paycore.ledger;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;

/**
 * An account in the double-entry ledger. It has no balance field: a balance is always summed from its entries.
 */
@Entity
@Table(name = "ledger_accounts")
public class LedgerAccount {

    /** Money the bank owes PayCore for captured payments. Created by V5. */
    public static final String CUSTOMER_CLEARING = "CUSTOMER_CLEARING";

    /** PayCore's fees. Created by V5. */
    public static final String FEE_REVENUE = "FEE_REVENUE";

    private static final String MERCHANT_PAYABLE_PREFIX = "MERCHANT_PAYABLE:";

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String code;

    @Enumerated(EnumType.STRING)
    private LedgerAccountType type;

    private UUID merchantId;

    /** Required by JPA. */
    protected LedgerAccount() {
    }

    private LedgerAccount(String code, LedgerAccountType type, UUID merchantId) {
        this.code = code;
        this.type = type;
        this.merchantId = merchantId;
    }

    /**
     * The account holding what PayCore owes one merchant.
     */
    public static LedgerAccount merchantPayable(UUID merchantId) {
        return new LedgerAccount(merchantPayableCode(merchantId), LedgerAccountType.LIABILITY, merchantId);
    }

    public static String merchantPayableCode(UUID merchantId) {
        return MERCHANT_PAYABLE_PREFIX + merchantId;
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public LedgerAccountType getType() {
        return type;
    }

    /** Empty for accounts shared by all merchants, such as {@link #FEE_REVENUE}. */
    public Optional<UUID> getMerchantId() {
        return Optional.ofNullable(merchantId);
    }
}
