package com.paycore.payment;

import com.paycore.common.ApiException;
import org.springframework.http.HttpStatus;

/**
 * Thrown when a payment is asked to move to a status its current status does not allow, such as capturing a
 * failed payment. Returned to the client as 409, because the request conflicts with the payment's current state.
 */
public class InvalidStateTransitionException extends ApiException {

    static final String INVALID_STATE_TRANSITION = "INVALID_STATE_TRANSITION";

    public InvalidStateTransitionException(PaymentStatus from, PaymentStatus to) {
        super(HttpStatus.CONFLICT, INVALID_STATE_TRANSITION,
                "A payment cannot move from %s to %s".formatted(from, to));
    }
}
