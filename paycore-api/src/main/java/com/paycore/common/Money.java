package com.paycore.common;

import java.util.Currency;
import java.util.Objects;

/**
 * An exact amount of money in the smallest unit of its currency, paise for INR. Using this type instead of a bare
 * long stops amounts in different currencies from being mixed, and arithmetic overflow throws instead of wrapping.
 */
public record Money(long paise, String currency) {

    public static final String INR = "INR";

    public Money {
        Objects.requireNonNull(currency, "currency");
        // Fails for anything that is not an ISO 4217 code, such as "inr" or "RS"
        Currency.getInstance(currency);
    }

    public static Money inr(long paise) {
        return new Money(paise, INR);
    }

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(paise, other.paise), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(paise, other.paise), currency);
    }

    private void requireSameCurrency(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Cannot combine %s with %s".formatted(currency, other.currency));
        }
    }
}
