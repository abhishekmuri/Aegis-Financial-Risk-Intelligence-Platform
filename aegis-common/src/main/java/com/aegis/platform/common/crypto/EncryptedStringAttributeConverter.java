package com.aegis.platform.common.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class EncryptedStringAttributeConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return DataEncryptionServiceHolder.required().encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return DataEncryptionServiceHolder.required().decrypt(dbData);
    }
}
