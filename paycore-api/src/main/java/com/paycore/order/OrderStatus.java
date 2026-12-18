package com.paycore.order;

/**
 * Where an order is in its life: waiting for payment, paid, or no longer payable.
 */
public enum OrderStatus {
    CREATED,
    PAID,
    EXPIRED
}
