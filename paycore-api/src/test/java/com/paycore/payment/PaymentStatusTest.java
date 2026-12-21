package com.paycore.payment;

import static com.paycore.payment.PaymentStatus.AUTHORIZED;
import static com.paycore.payment.PaymentStatus.CAPTURED;
import static com.paycore.payment.PaymentStatus.CREATED;
import static com.paycore.payment.PaymentStatus.FAILED;
import static com.paycore.payment.PaymentStatus.PARTIALLY_REFUNDED;
import static com.paycore.payment.PaymentStatus.REFUNDED;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Checks every possible pair of statuses, all 36, against the transitions in the PayCore spec. Listing the allowed
 * ones and expecting everything else to be refused means a newly added status starts out refused everywhere.
 */
class PaymentStatusTest {

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED_TRANSITIONS = Map.of(
            CREATED, Set.of(AUTHORIZED, FAILED),
            AUTHORIZED, Set.of(CAPTURED, FAILED),
            CAPTURED, Set.of(PARTIALLY_REFUNDED, REFUNDED),
            // A second partial refund that still leaves money unrefunded keeps the payment PARTIALLY_REFUNDED
            PARTIALLY_REFUNDED, Set.of(PARTIALLY_REFUNDED, REFUNDED),
            REFUNDED, Set.of(),
            FAILED, Set.of());

    @ParameterizedTest(name = "{0} -> {1} allowed: {2}")
    @MethodSource("everyPairOfStatuses")
    void transitionIsAllowedOnlyWhenTheSpecListsIt(PaymentStatus from, PaymentStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    static Stream<Arguments> everyPairOfStatuses() {
        return Arrays.stream(PaymentStatus.values())
                .flatMap(from -> Arrays.stream(PaymentStatus.values())
                        .map(to -> Arguments.of(from, to, ALLOWED_TRANSITIONS.get(from).contains(to))));
    }
}
