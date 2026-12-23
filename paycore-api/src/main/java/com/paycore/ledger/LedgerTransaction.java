package com.paycore.ledger;

import com.paycore.common.Money;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One movement of money: two or more legs whose debits equal their credits. {@link Builder#build} refuses anything
 * else, so an unbalanced transaction can never exist, let alone be saved.
 */
public final class LedgerTransaction {

    private final UUID id;
    private final UUID paymentId;
    private final List<Leg> legs;

    private LedgerTransaction(UUID id, UUID paymentId, List<Leg> legs) {
        this.id = id;
        this.paymentId = paymentId;
        this.legs = legs;
    }

    public static Builder forPayment(UUID paymentId) {
        return new Builder(Objects.requireNonNull(paymentId, "paymentId"));
    }

    public UUID id() {
        return id;
    }

    public UUID paymentId() {
        return paymentId;
    }

    /** Unmodifiable, so a built transaction cannot be unbalanced afterwards. */
    public List<Leg> legs() {
        return legs;
    }

    /**
     * The rows to save, one per leg, all sharing this transaction's id.
     */
    public List<LedgerEntry> toEntries(Instant now) {
        return legs.stream()
                .map(leg -> new LedgerEntry(id, leg.accountId(), paymentId, leg.direction(), leg.amount(), now))
                .toList();
    }

    /**
     * One side of the movement. The amount is always positive: the direction says which way the money moved.
     */
    public record Leg(UUID accountId, EntryDirection direction, Money amount) {

        public Leg {
            Objects.requireNonNull(accountId, "accountId");
            Objects.requireNonNull(direction, "direction");
            Objects.requireNonNull(amount, "amount");
            if (amount.paise() <= 0) {
                throw new IllegalArgumentException("A ledger leg must be positive, was " + amount.paise());
            }
        }
    }

    /**
     * Collects legs, then checks them all at once in {@link #build}.
     */
    public static final class Builder {

        private static final int MINIMUM_LEGS = 2;

        private final UUID paymentId;
        private final List<Leg> legs = new ArrayList<>();

        private Builder(UUID paymentId) {
            this.paymentId = paymentId;
        }

        public Builder debit(UUID accountId, Money amount) {
            legs.add(new Leg(accountId, EntryDirection.DEBIT, amount));
            return this;
        }

        public Builder credit(UUID accountId, Money amount) {
            legs.add(new Leg(accountId, EntryDirection.CREDIT, amount));
            return this;
        }

        /**
         * Throws IllegalStateException unless there are at least two legs, in one currency, whose debits equal
         * their credits. That is a bug in our code, not a client mistake, so it surfaces as a 500.
         */
        public LedgerTransaction build() {
            if (legs.size() < MINIMUM_LEGS) {
                throw new IllegalStateException(
                        "A ledger transaction needs at least %d legs, had %d".formatted(MINIMUM_LEGS, legs.size()));
            }
            String currency = singleCurrency();
            Money debits = total(EntryDirection.DEBIT, currency);
            Money credits = total(EntryDirection.CREDIT, currency);
            if (!debits.equals(credits)) {
                throw new IllegalStateException("Unbalanced ledger transaction for payment %s: debits %d, credits %d"
                        .formatted(paymentId, debits.paise(), credits.paise()));
            }
            return new LedgerTransaction(UUID.randomUUID(), paymentId, List.copyOf(legs));
        }

        private String singleCurrency() {
            List<String> currencies = legs.stream().map(leg -> leg.amount().currency()).distinct().toList();
            if (currencies.size() > 1) {
                throw new IllegalStateException("A ledger transaction must use one currency, had " + currencies);
            }
            return currencies.getFirst();
        }

        // Money.plus uses Math.addExact, so a total too large for a long throws instead of turning negative
        private Money total(EntryDirection direction, String currency) {
            Money total = new Money(0, currency);
            for (Leg leg : legs) {
                if (leg.direction() == direction) {
                    total = total.plus(leg.amount());
                }
            }
            return total;
        }
    }
}
