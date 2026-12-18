package com.paycore.order;

import java.time.Instant;
import java.util.UUID;

/**
 * An order as merchants see it. The receipt is null when the merchant did not send one.
 */
public record OrderResponse(
        UUID id, long amountPaise, String currency, String receipt, OrderStatus status, Instant createdAt) {

    static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(), order.getAmount().paise(), order.getAmount().currency(), order.getReceipt(),
                order.getStatus(), order.getCreatedAt());
    }
}
