package com.paycore.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Checks that directions survive the trip to their one-letter database code and back.
 */
class EntryDirectionTest {

    @Test
    void everyDirectionReadsBackFromItsCode() {
        for (EntryDirection direction : EntryDirection.values()) {
            assertThat(EntryDirection.fromCode(direction.code())).isEqualTo(direction);
        }
    }

    @Test
    void unknownCodeIsRejected() {
        assertThatThrownBy(() -> EntryDirection.fromCode('X')).isInstanceOf(IllegalArgumentException.class);
    }
}
