package com.paycore.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * What a merchant sends to create an order. The receipt is optional, but an empty one is rejected, because two
 * empty receipts would clash as duplicates.
 */
public record CreateOrderRequest(
        // Long, not long: a missing amount must fail as missing, not arrive as 0
        @NotNull @Positive Long amountPaise,
        @Size(min = 1, max = CreateOrderRequest.MAX_RECEIPT_LENGTH) String receipt) {

    static final int MAX_RECEIPT_LENGTH = 64;
}
