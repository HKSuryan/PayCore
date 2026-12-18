package com.paycore.order;

import com.paycore.common.ApiException;
import com.paycore.common.Money;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates orders and finds them for the merchant that owns them.
 */
@Service
public class OrderService {

    static final String ORDER_NOT_FOUND = "ORDER_NOT_FOUND";
    static final String RECEIPT_ALREADY_USED = "RECEIPT_ALREADY_USED";

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, Clock clock) {
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse createOrder(UUID merchantId, CreateOrderRequest request) {
        String receipt = request.receipt();
        if (receipt != null && orderRepository.existsByMerchantIdAndReceipt(merchantId, receipt)) {
            throw receiptAlreadyUsed();
        }
        // Postgres keeps microseconds, so the creation response must not show more than a later read will
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        // PayCore supports one currency, so clients cannot choose it
        Money amount = Money.inr(request.amountPaise());
        Order order = saveOrder(Order.create(merchantId, amount, receipt, now));

        log.info("Order created orderId={} merchantId={} amountPaise={}",
                order.getId(), merchantId, order.getAmount().paise());
        return OrderResponse.from(order);
    }

    /**
     * Another merchant's order is reported as not found, so its existence is never revealed.
     */
    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID merchantId, UUID orderId) {
        return orderRepository.findByIdAndMerchantId(orderId, merchantId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, ORDER_NOT_FOUND, "Order not found"));
    }

    private Order saveOrder(Order order) {
        try {
            // Flushing now makes a violated constraint surface here instead of at commit
            return orderRepository.saveAndFlush(order);
        } catch (DataIntegrityViolationException exception) {
            // Two simultaneous requests can both pass the receipt check; the UNIQUE constraint stops the second
            throw receiptAlreadyUsed();
        }
    }

    private static ApiException receiptAlreadyUsed() {
        return new ApiException(
                HttpStatus.CONFLICT, RECEIPT_ALREADY_USED, "You already have an order with this receipt");
    }
}
