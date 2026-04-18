package com.aegis.platform.common.crypto;

import org.springframework.stereotype.Component;

@Component
public class DataEncryptionServiceHolder {

    private static DataEncryptionService delegate;

    public DataEncryptionServiceHolder(DataEncryptionService delegate) {
        DataEncryptionServiceHolder.delegate = delegate;
    }

    static DataEncryptionService required() {
        if (delegate == null) {
            throw new IllegalStateException("DataEncryptionService has not been initialized");
        }
        return delegate;
    }
}
