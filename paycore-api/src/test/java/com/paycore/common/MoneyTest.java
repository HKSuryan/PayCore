package com.paycore.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Checks that money arithmetic is exact, never silently overflows, and never mixes currencies.
 */
class MoneyTest {

    private static final Money USD_ONE_DOLLAR = new Money(100, "USD");

    @Test
    void plusAddsAmountsInSameCurrency() {
        assertThat(Money.inr(49_900).plus(Money.inr(100))).isEqualTo(Money.inr(50_000));
    }

    @Test
    void minusSubtractsAmountsInSameCurrency() {
        assertThat(Money.inr(50_000).minus(Money.inr(100))).isEqualTo(Money.inr(49_900));
    }

    @Test
    void plusFailsInsteadOfWrappingAroundOnOverflow() {
        // Plain + would silently turn this into a large negative amount
        assertThatThrownBy(() -> Money.inr(Long.MAX_VALUE).plus(Money.inr(1)))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void minusFailsInsteadOfWrappingAroundOnOverflow() {
        assertThatThrownBy(() -> Money.inr(Long.MIN_VALUE).minus(Money.inr(1)))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void combiningDifferentCurrenciesFails() {
        assertThatThrownBy(() -> Money.inr(100).plus(USD_ONE_DOLLAR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot combine INR with USD");
        assertThatThrownBy(() -> Money.inr(100).minus(USD_ONE_DOLLAR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void currencyMustBeIsoCode() {
        assertThatThrownBy(() -> new Money(100, "inr")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(100, "RS")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(100, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void equalAmountsInSameCurrencyAreEqual() {
        assertThat(Money.inr(100)).isEqualTo(new Money(100, "INR")).isNotEqualTo(USD_ONE_DOLLAR);
    }
}
