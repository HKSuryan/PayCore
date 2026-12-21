package com.paycore.payment;

/**
 * Where a payment is in its life. Which moves between statuses are allowed is decided here and nowhere else.
 */
public enum PaymentStatus {
    CREATED,
    AUTHORIZED,
    CAPTURED,
    PARTIALLY_REFUNDED,
    REFUNDED,
    FAILED;

    /**
     * Says whether a payment in this status may move to {@code next}.
     */
    public boolean canTransitionTo(PaymentStatus next) {
        // No default branch: adding a status then fails to compile until its moves are decided here
        return switch (this) {
            case CREATED -> next == AUTHORIZED || next == FAILED;
            case AUTHORIZED -> next == CAPTURED || next == FAILED;
            // A partial refund that still leaves money unrefunded keeps the payment PARTIALLY_REFUNDED
            case CAPTURED, PARTIALLY_REFUNDED -> next == PARTIALLY_REFUNDED || next == REFUNDED;
            case REFUNDED, FAILED -> false;
        };
    }
}
