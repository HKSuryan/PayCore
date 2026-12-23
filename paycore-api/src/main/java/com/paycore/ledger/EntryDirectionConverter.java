package com.paycore.ledger;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Stores an {@link EntryDirection} as 'D' or 'C', matching the CHECK constraint on ledger_entries.direction.
 */
@Converter
class EntryDirectionConverter implements AttributeConverter<EntryDirection, Character> {

    @Override
    public Character convertToDatabaseColumn(EntryDirection direction) {
        return direction.code();
    }

    @Override
    public EntryDirection convertToEntityAttribute(Character code) {
        return EntryDirection.fromCode(code);
    }
}
