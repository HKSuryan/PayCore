package com.paycore.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paycore.common.Money;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Checks that only balanced, single-currency transactions of two or more positive legs can be built.
 */
class LedgerTransactionTest {

    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final UUID CLEARING = UUID.randomUUID();
    private static final UUID MERCHANT_PAYABLE = UUID.randomUUID();
    private static final UUID FEE_REVENUE = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");

    @Test
    void captureWithFeeBuildsThreeBalancedLegs() {
        // When: ₹1,000 captured at a 2% fee, the example from the spec
        LedgerTransaction transaction = captureOfOneThousandRupees();

        // Then
        assertThat(transaction.paymentId()).isEqualTo(PAYMENT_ID);
        assertThat(transaction.legs()).containsExactly(
                new LedgerTransaction.Leg(CLEARING, EntryDirection.DEBIT, Money.inr(100_000)),
                new LedgerTransaction.Leg(MERCHANT_PAYABLE, EntryDirection.CREDIT, Money.inr(98_000)),
                new LedgerTransaction.Leg(FEE_REVENUE, EntryDirection.CREDIT, Money.inr(2_000)));
    }

    @Test
    void unbalancedTransactionIsRejected() {
        // Given: the fee leg is missing, so ₹20 would vanish
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(100_000))
                .credit(MERCHANT_PAYABLE, Money.inr(98_000));

        // When / Then
        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("debits 100000, credits 98000");
    }

    @Test
    void transactionWithOnlyDebitsIsRejected() {
        // Given: legs are positive, so credits of zero can never match the debits
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(500))
                .debit(FEE_REVENUE, Money.inr(500));

        // When / Then
        assertThatThrownBy(builder::build).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void singleLegIsRejected() {
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(100_000));

        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A ledger transaction needs at least 2 legs, had 1");
    }

    @Test
    void zeroOrNegativeLegIsRejected() {
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID);

        assertThatThrownBy(() -> builder.debit(CLEARING, Money.inr(0)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> builder.credit(MERCHANT_PAYABLE, Money.inr(-100)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mixedCurrenciesAreRejected() {
        // Given: the amounts match, but rupees and dollars are not the same money
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(100))
                .credit(MERCHANT_PAYABLE, new Money(100, "USD"));

        // When / Then
        assertThatThrownBy(builder::build)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("one currency");
    }

    @Test
    void totalTooLargeForLongThrowsInsteadOfWrapping() {
        // Given: without addExact the debits would wrap around to a negative number
        LedgerTransaction.Builder builder = LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(Long.MAX_VALUE))
                .debit(CLEARING, Money.inr(1))
                .credit(MERCHANT_PAYABLE, Money.inr(Long.MAX_VALUE));

        // When / Then
        assertThatThrownBy(builder::build).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void legsOfBuiltTransactionCannotBeChanged() {
        // Given
        LedgerTransaction transaction = captureOfOneThousandRupees();
        List<LedgerTransaction.Leg> legs = transaction.legs();
        LedgerTransaction.Leg extraLeg = new LedgerTransaction.Leg(CLEARING, EntryDirection.DEBIT, Money.inr(1));

        // When / Then
        assertThatThrownBy(() -> legs.add(extraLeg)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void eachBuildIsANewTransaction() {
        assertThat(captureOfOneThousandRupees().id()).isNotEqualTo(captureOfOneThousandRupees().id());
    }

    @Test
    void entriesShareTheTransactionIdAndKeepEachLeg() {
        // Given
        LedgerTransaction transaction = captureOfOneThousandRupees();

        // When
        List<LedgerEntry> entries = transaction.toEntries(NOW);

        // Then
        assertThat(entries).hasSize(3).allSatisfy(entry -> {
            assertThat(entry.getTransactionId()).isEqualTo(transaction.id());
            assertThat(entry.getPaymentId()).contains(PAYMENT_ID);
            assertThat(entry.getCreatedAt()).isEqualTo(NOW);
        });
        assertThat(entries.get(1).getAccountId()).isEqualTo(MERCHANT_PAYABLE);
        assertThat(entries.get(1).getDirection()).isEqualTo(EntryDirection.CREDIT);
        assertThat(entries.get(1).getAmount()).isEqualTo(Money.inr(98_000));
    }

    private static LedgerTransaction captureOfOneThousandRupees() {
        return LedgerTransaction.forPayment(PAYMENT_ID)
                .debit(CLEARING, Money.inr(100_000))
                .credit(MERCHANT_PAYABLE, Money.inr(98_000))
                .credit(FEE_REVENUE, Money.inr(2_000))
                .build();
    }
}
