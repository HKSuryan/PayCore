package com.paycore.payment;

import com.paycore.merchant.AuthenticatedMerchant;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for paying orders.
 */
@RestController
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * Returns 201 whether the bank approved or declined: either way a payment now exists, and its status says
     * which. Only a bank that gave no answer turns into an error (502).
     */
    @PostMapping("/v1/orders/{orderId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse payOrder(
            @AuthenticationPrincipal AuthenticatedMerchant merchant, @PathVariable UUID orderId,
            @Valid @RequestBody CreatePaymentRequest request) {
        return paymentService.payOrder(merchant.merchantId(), orderId, request);
    }
}
