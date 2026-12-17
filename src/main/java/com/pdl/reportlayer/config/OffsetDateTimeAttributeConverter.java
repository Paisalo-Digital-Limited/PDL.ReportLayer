package com.pdl.reportlayer.config;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * JPA AttributeConverter for OffsetDateTime.
 * Converts between OffsetDateTime (Java) and LocalDateTime (database).
 * Uses UTC as the standard timezone for conversions.
 */
//TODO: use EPOCH instead of this convertor
@Converter(autoApply = true)
public class OffsetDateTimeAttributeConverter implements AttributeConverter<OffsetDateTime, LocalDateTime> {

    @Override
    public LocalDateTime convertToDatabaseColumn(OffsetDateTime attribute) {
        if (attribute == null) {
            return null;
        }
        // Convert to UTC and strip timezone info for database storage
        return attribute.atZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    @Override
    public OffsetDateTime convertToEntityAttribute(LocalDateTime dbData) {
        if (dbData == null) {
            return null;
        }
        // Assume database stores UTC, add UTC offset
        return dbData.atOffset(ZoneOffset.UTC);
    }
}
