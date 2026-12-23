package com.paycore.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paycore.PostgresTestConfiguration;
import com.paycore.common.Money;
import com.paycore.merchant.Merchant;
import com.paycore.merchant.MerchantRepository;
import com.paycore.order.Order;
import com.paycore.order.OrderRepository;
import com.paycore.payment.Payment;
import com.paycore.payment.PaymentMethod;
import com.paycore.payment.PaymentRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Checks that the ledger maps to the V5 tables, that V5 creates the shared accounts, and that the database itself
 * refuses impossible entries. Each test runs in a transaction that is rolled back afterwards.
 */
@DataJpaTest(showSql = false)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestConfiguration.class)
class LedgerRepositoryIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
    private static final Money AMOUNT = Money.inr(100_000);

    private final LedgerAccountRepository accountRepository;
    private final LedgerEntryRepository entryRepository;
    private final MerchantRepository merchantRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;

    @Autowired
    LedgerRepositoryIntegrationTest(
            LedgerAccountRepository accountRepository, LedgerEntryRepository entryRepository,
            MerchantRepository merchantRepository, OrderRepository orderRepository,
            PaymentRepository paymentRepository, EntityManager entityManager, JdbcTemplate jdbcTemplate) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.merchantRepository = merchantRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.entityManager = entityManager;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Test
    void sharedAccountsExistFromTheStart() {
        LedgerAccount clearing = accountRepository.findByCode(LedgerAccount.CUSTOMER_CLEARING).orElseThrow();
        LedgerAccount fees = accountRepository.findByCode(LedgerAccount.FEE_REVENUE).orElseThrow();

        assertThat(clearing.getType()).isEqualTo(LedgerAccountType.ASSET);
        assertThat(fees.getType()).isEqualTo(LedgerAccountType.REVENUE);
        assertThat(clearing.getMerchantId()).isEmpty();
    }

    @Test
    void merchantPayableAccountReadsBackAsLiability() {
        // Given
        Merchant merchant = newMerchant();
        accountRepository.saveAndFlush(LedgerAccount.merchantPayable(merchant.getId()));
        entityManager.clear();

        // When
        LedgerAccount loaded = accountRepository
                .findByCode(LedgerAccount.merchantPayableCode(merchant.getId())).orElseThrow();

        // Then
        assertThat(loaded.getType()).isEqualTo(LedgerAccountType.LIABILITY);
        assertThat(loaded.getMerchantId()).contains(merchant.getId());
    }

    @Test
    void savedTransactionReadsBackLegByLeg() {
        // Given
        Payment payment = newPayment();
        LedgerAccount clearing = accountRepository.findByCode(LedgerAccount.CUSTOMER_CLEARING).orElseThrow();
        LedgerAccount fees = accountRepository.findByCode(LedgerAccount.FEE_REVENUE).orElseThrow();
        LedgerAccount payable = accountRepository.save(LedgerAccount.merchantPayable(payment.getMerchantId()));
        LedgerTransaction transaction = LedgerTransaction.forPayment(payment.getId())
                .debit(clearing.getId(), AMOUNT)
                .credit(payable.getId(), Money.inr(98_000))
                .credit(fees.getId(), Money.inr(2_000))
                .build();

        // When
        entryRepository.saveAll(transaction.toEntries(NOW));
        entityManager.flush();
        entityManager.clear();
        List<LedgerEntry> loaded = entryRepository.findByTransactionIdOrderById(transaction.id());

        // Then
        assertThat(loaded).extracting(LedgerEntry::getDirection)
                .containsExactly(EntryDirection.DEBIT, EntryDirection.CREDIT, EntryDirection.CREDIT);
        assertThat(loaded).extracting(LedgerEntry::getAmount)
                .containsExactly(AMOUNT, Money.inr(98_000), Money.inr(2_000));
        assertThat(loaded).allSatisfy(entry -> assertThat(entry.getPaymentId()).contains(payment.getId()));
    }

    @Test
    void databaseRefusesZeroAmountEntry() {
        UUID clearingId = accountRepository.findByCode(LedgerAccount.CUSTOMER_CLEARING).orElseThrow().getId();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO ledger_entries (transaction_id, account_id, direction, amount, currency)
                VALUES (?, ?, 'D', 0, 'INR')""", UUID.randomUUID(), clearingId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRefusesUnknownDirection() {
        UUID clearingId = accountRepository.findByCode(LedgerAccount.CUSTOMER_CLEARING).orElseThrow().getId();

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO ledger_entries (transaction_id, account_id, direction, amount, currency)
                VALUES (?, ?, 'X', 100, 'INR')""", UUID.randomUUID(), clearingId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Merchant newMerchant() {
        String email = "ledger-" + UUID.randomUUID() + "@shop.in";
        return merchantRepository.save(new Merchant("Test Shop", email, "whsec_test", NOW));
    }

    private Payment newPayment() {
        Merchant merchant = newMerchant();
        Order order = orderRepository.save(Order.create(merchant.getId(), AMOUNT, null, NOW));
        return paymentRepository.save(
                Payment.create(order.getId(), merchant.getId(), order.getAmount(), PaymentMethod.CARD, NOW));
    }
}
