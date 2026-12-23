package com.paycore.ledger;

/**
 * Which side of an account a ledger entry is on. Stored as the single letter the database expects.
 */
public enum EntryDirection {
    DEBIT('D'),
    CREDIT('C');

    private final char code;

    EntryDirection(char code) {
        this.code = code;
    }

    public char code() {
        return code;
    }

    /**
     * Reads a direction back from its stored letter.
     */
    public static EntryDirection fromCode(char code) {
        for (EntryDirection direction : values()) {
            if (direction.code == code) {
                return direction;
            }
        }
        throw new IllegalArgumentException("Unknown entry direction code: " + code);
    }
}
