package com.paycore.order;

import com.paycore.merchant.AuthenticatedMerchant;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for a merchant's orders. The merchant always comes from the API key, never from the request.
 */
@RestController
@RequestMapping(OrderController.ORDERS_PATH)
public class OrderController {

    static final String ORDERS_PATH = "/v1/orders";

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @AuthenticationPrincipal AuthenticatedMerchant merchant,
            @Valid @RequestBody CreateOrderRequest request) {
        OrderResponse order = orderService.createOrder(merchant.merchantId(), request);
        return ResponseEntity.created(URI.create(ORDERS_PATH + "/" + order.id())).body(order);
    }

    @GetMapping("/{orderId}")
    public OrderResponse getOrder(
            @AuthenticationPrincipal AuthenticatedMerchant merchant, @PathVariable UUID orderId) {
        return orderService.getOrder(merchant.merchantId(), orderId);
    }
}
