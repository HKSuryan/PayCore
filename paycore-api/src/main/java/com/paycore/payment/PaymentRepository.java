package com.paycore.payment;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and finds payments. Merchant-scoped lookups are added with the endpoints that need them.
 */
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    boolean existsByOrderIdAndStatusNot(UUID orderId, PaymentStatus status);
}
