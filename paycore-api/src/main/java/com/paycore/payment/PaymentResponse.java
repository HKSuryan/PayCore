package com.paycore.payment;

import java.time.Instant;
import java.util.UUID;

/**
 * A payment as merchants see it. The failure reason is null unless the payment failed.
 */
public record PaymentResponse(
        UUID id, UUID orderId, long amountPaise, String currency, PaymentMethod method, PaymentStatus status,
        String failureReason, Instant createdAt) {

    static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(), payment.getOrderId(), payment.getAmount().paise(), payment.getAmount().currency(),
                payment.getMethod(), payment.getStatus(), payment.getFailureReason().orElse(null),
                payment.getCreatedAt());
    }
}
