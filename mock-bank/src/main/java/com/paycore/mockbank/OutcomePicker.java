package com.paycore.mockbank;

import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Decides what the bank does with a request: what the caller asked for, or a random outcome that roughly matches
 * a real bank.
 */
@Component
public class OutcomePicker {

    static final int SUCCESS_PERCENT = 85;
    static final int DECLINE_PERCENT = 10;
    private static final int PERCENT = 100;

    private final RandomGenerator random = RandomGenerator.getDefault();

    public SimulatedOutcome pick(SimulatedOutcome requested) {
        if (requested != null) {
            return requested;
        }
        return forRoll(random.nextInt(PERCENT));
    }

    /**
     * Maps a roll from 0 to 99 to an outcome: 85% success, 10% decline, 5% timeout.
     */
    static SimulatedOutcome forRoll(int roll) {
        if (roll < SUCCESS_PERCENT) {
            return SimulatedOutcome.SUCCESS;
        }
        if (roll < SUCCESS_PERCENT + DECLINE_PERCENT) {
            return SimulatedOutcome.DECLINE;
        }
        return SimulatedOutcome.TIMEOUT;
    }
}
