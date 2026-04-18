package com.aegis.platform.common.crypto;

public interface DataEncryptionService {

    String encrypt(String plaintext);

    String decrypt(String ciphertext);
}
