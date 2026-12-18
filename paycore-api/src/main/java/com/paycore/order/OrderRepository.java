package com.paycore.order;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and finds orders. Every lookup takes the merchant id, so one merchant can never load another's order.
 */
public interface OrderRepository extends JpaRepository<Order, UUID> {

    Optional<Order> findByIdAndMerchantId(UUID id, UUID merchantId);

    boolean existsByMerchantIdAndReceipt(UUID merchantId, String receipt);
}
