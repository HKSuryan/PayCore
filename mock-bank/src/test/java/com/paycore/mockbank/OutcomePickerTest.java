package com.paycore.mockbank;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Checks that a requested outcome always wins, and that random rolls split 85 / 10 / 5.
 */
class OutcomePickerTest {

    private final OutcomePicker outcomePicker = new OutcomePicker();

    @ParameterizedTest
    @EnumSource(SimulatedOutcome.class)
    void requestedOutcomeIsAlwaysUsed(SimulatedOutcome requested) {
        assertThat(outcomePicker.pick(requested)).isEqualTo(requested);
    }

    @ParameterizedTest(name = "roll {0} -> {1}")
    @CsvSource({"0, SUCCESS", "84, SUCCESS", "85, DECLINE", "94, DECLINE", "95, TIMEOUT", "99, TIMEOUT"})
    void rollsSplitIntoEightyFiveTenAndFivePercent(int roll, SimulatedOutcome expected) {
        assertThat(OutcomePicker.forRoll(roll)).isEqualTo(expected);
    }

    @Test
    void randomPickAlwaysReturnsAnOutcome() {
        assertThat(outcomePicker.pick(null)).isNotNull();
    }
}
