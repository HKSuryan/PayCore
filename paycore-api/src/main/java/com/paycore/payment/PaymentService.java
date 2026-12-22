package com.paycore.payment;

import com.paycore.common.ApiException;
import com.paycore.common.Money;
import com.paycore.order.OrderResponse;
import com.paycore.order.OrderService;
import com.paycore.order.OrderStatus;
import com.paycore.payment.bank.BankAuthorizationRequest;
import com.paycore.payment.bank.BankClient;
import com.paycore.payment.bank.BankDecision;
import com.paycore.payment.bank.BankUnavailableException;
import com.paycore.payment.bank.SimulatedOutcome;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Pays orders by asking the bank to authorize them.
 *
 * <p>Uses TransactionTemplate rather than {@code @Transactional}, for two reasons. The bank call must happen
 * between two transactions, never inside one, and the template makes each boundary visible in the code. And
 * {@code @Transactional} on a method called from this same class would be silently ignored, because Spring only
 * applies it to calls that come through the bean from outside.
 */
@Service
public class PaymentService {

    static final String ORDER_NOT_PAYABLE = "ORDER_NOT_PAYABLE";
    static final String PAYMENT_ALREADY_EXISTS = "PAYMENT_ALREADY_EXISTS";
    static final String BANK_UNAVAILABLE_REASON = "BANK_UNAVAILABLE";

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final OrderService orderService;
    private final BankClient bankClient;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public PaymentService(
            PaymentRepository paymentRepository, OrderService orderService, BankClient bankClient,
            PlatformTransactionManager transactionManager, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.orderService = orderService;
        this.bankClient = bankClient;
        this.transactions = new TransactionTemplate(transactionManager);
        this.clock = clock;
    }

    /**
     * Saves the payment, asks the bank, then records its answer: three steps, with no database transaction open
     * while the bank is deciding. A slow bank therefore never holds one of the few database connections.
     */
    public PaymentResponse payOrder(UUID merchantId, UUID orderId, CreatePaymentRequest request) {
        Payment payment = createPayment(merchantId, orderId, request.method());
        BankDecision decision = askBank(payment, request.simulatedOutcome());
        return transactions.execute(status -> recordDecision(payment.getId(), decision));
    }

    private Payment createPayment(UUID merchantId, UUID orderId, PaymentMethod method) {
        try {
            return transactions.execute(status -> saveNewPayment(merchantId, orderId, method));
        } catch (DataIntegrityViolationException exception) {
            // Two simultaneous requests can both pass the check below; the partial unique index stops the second
            throw paymentAlreadyExists();
        }
    }

    private Payment saveNewPayment(UUID merchantId, UUID orderId, PaymentMethod method) {
        // Throws 404 for another merchant's order, so its existence is never revealed
        OrderResponse order = orderService.getOrder(merchantId, orderId);
        if (order.status() != OrderStatus.CREATED) {
            throw new ApiException(HttpStatus.CONFLICT, ORDER_NOT_PAYABLE, "This order can no longer be paid");
        }
        if (paymentRepository.existsByOrderIdAndStatusNot(orderId, PaymentStatus.FAILED)) {
            throw paymentAlreadyExists();
        }
        Money amount = new Money(order.amountPaise(), order.currency());
        return paymentRepository.saveAndFlush(Payment.create(orderId, merchantId, amount, method, clock.instant()));
    }

    /**
     * After BankUnavailableException the outcome is unknown: the bank may have approved the payment after we
     * stopped waiting. The payment is recorded as FAILED, as the spec says, and reconciliation with the bank must
     * later find any money the bank did take.
     */
    private BankDecision askBank(Payment payment, SimulatedOutcome simulatedOutcome) {
        BankAuthorizationRequest request = new BankAuthorizationRequest(
                payment.getId(), payment.getAmount(), payment.getMethod(), simulatedOutcome);
        try {
            return bankClient.authorize(request);
        } catch (BankUnavailableException exception) {
            transactions.executeWithoutResult(status -> markBankUnavailable(payment.getId()));
            throw exception;
        }
    }

    private PaymentResponse recordDecision(UUID paymentId, BankDecision decision) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        Instant now = clock.instant();
        switch (decision) {
            case BankDecision.Approved approved -> payment.authorize(approved.bankReference(), now);
            case BankDecision.Declined declined -> payment.fail(declined.reason(), now);
        }
        log.info("Payment decided paymentId={} orderId={} status={} amountPaise={}",
                paymentId, payment.getOrderId(), payment.getStatus(), payment.getAmount().paise());
        return PaymentResponse.from(payment);
    }

    private void markBankUnavailable(UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId).orElseThrow();
        payment.fail(BANK_UNAVAILABLE_REASON, clock.instant());
        log.warn("Payment failed without bank answer paymentId={} orderId={}", paymentId, payment.getOrderId());
    }

    private static ApiException paymentAlreadyExists() {
        return new ApiException(HttpStatus.CONFLICT, PAYMENT_ALREADY_EXISTS,
                "This order already has a payment that is in progress or succeeded");
    }
}
