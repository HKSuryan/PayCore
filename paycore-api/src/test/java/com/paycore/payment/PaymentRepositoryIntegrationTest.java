package com.paycore.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paycore.PostgresTestConfiguration;
import com.paycore.common.Money;
import com.paycore.merchant.Merchant;
import com.paycore.merchant.MerchantRepository;
import com.paycore.order.Order;
import com.paycore.order.OrderRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Checks that payments map to the V3 table and that the database itself refuses impossible amounts. Each test
 * runs in a transaction that is rolled back afterwards.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestConfiguration.class)
class PaymentRepositoryIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");
    private static final Money ORDER_AMOUNT = Money.inr(49_900);

    private final PaymentRepository paymentRepository;
    private final MerchantRepository merchantRepository;
    private final OrderRepository orderRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    PaymentRepositoryIntegrationTest(
            PaymentRepository paymentRepository, MerchantRepository merchantRepository,
            OrderRepository orderRepository, EntityManager entityManager, JdbcTemplate jdbcTemplate) {
        this.paymentRepository = paymentRepository;
        this.merchantRepository = merchantRepository;
        this.orderRepository = orderRepository;
        this.entityManager = entityManager;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void savedPaymentReadsBackAsCreated() {
        // Given
        Payment payment = paymentRepository.saveAndFlush(newPaymentForNewOrder());
        // Forces the read below to come from the database instead of Hibernate's memory
        entityManager.clear();

        // When
        Payment loaded = paymentRepository.findById(payment.getId()).orElseThrow();

        // Then
        assertThat(loaded.getStatus()).isEqualTo(PaymentStatus.CREATED);
        assertThat(loaded.getAmount()).isEqualTo(ORDER_AMOUNT);
        assertThat(loaded.getMethod()).isEqualTo(PaymentMethod.UPI);
        assertThat(loaded.getVersion()).isZero();
        assertThat(loaded.getCreatedAt()).isEqualTo(NOW);
        assertThat(loaded.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void databaseRefusesToRefundMoreThanWasPaid() {
        // Given
        Payment payment = paymentRepository.saveAndFlush(newPaymentForNewOrder());

        // When / Then
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE payments SET amount_refunded = amount + 1 WHERE id = ?", payment.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Payment newPaymentForNewOrder() {
        String email = "payments-" + UUID.randomUUID() + "@shop.in";
        Merchant merchant = merchantRepository.save(new Merchant("Test Shop", email, "whsec_test", NOW));
        Order order = orderRepository.save(Order.create(merchant.getId(), ORDER_AMOUNT, null, NOW));
        return Payment.create(order.getId(), merchant.getId(), order.getAmount(), PaymentMethod.UPI, NOW);
    }
}
