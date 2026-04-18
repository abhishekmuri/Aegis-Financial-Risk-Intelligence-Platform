package com.aegis.platform.common.crypto;

import com.aegis.platform.common.secrets.SecretResolver;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class DefaultDataEncryptionService implements DataEncryptionService {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH_BITS = 128;
    private static final int GCM_IV_LENGTH = 12;

    private final AegisEncryptionProperties properties;
    private final SecretResolver secretResolver;
    private final SecureRandom secureRandom = new SecureRandom();

    public DefaultDataEncryptionService(AegisEncryptionProperties properties, SecretResolver secretResolver) {
        this.properties = properties;
        this.secretResolver = secretResolver;
    }

    @Override
    public String encrypt(String plaintext) {
        if (plaintext == null || !properties.isEnabled()) {
            return plaintext;
        }
        try {
            byte[] iv = new byte[GCM_IV_LENGTH];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey(), new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return "enc:v1:" + Base64.getEncoder().encodeToString(iv) + ":" + Base64.getEncoder().encodeToString(ciphertext);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to encrypt persistent data", ex);
        }
    }

    @Override
    public String decrypt(String ciphertext) {
        if (ciphertext == null || !properties.isEnabled() || !ciphertext.startsWith("enc:v1:")) {
            return ciphertext;
        }
        try {
            String[] parts = ciphertext.split(":", 4);
            byte[] iv = Base64.getDecoder().decode(parts[2]);
            byte[] encrypted = Base64.getDecoder().decode(parts[3]);
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to decrypt persistent data", ex);
        }
    }

    private SecretKeySpec secretKey() throws Exception {
        String secret = secretResolver.resolveRequired(properties.getDataKeyRef());
        byte[] keyBytes;
        if (secret.startsWith("base64:")) {
            keyBytes = Base64.getDecoder().decode(secret.substring("base64:".length()));
        } else {
            try {
                byte[] decoded = Base64.getDecoder().decode(secret);
                keyBytes = decoded.length == 16 || decoded.length == 24 || decoded.length == 32
                        ? decoded
                        : MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            } catch (IllegalArgumentException ex) {
                keyBytes = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            }
        }
        return new SecretKeySpec(keyBytes.length == 16 || keyBytes.length == 24 || keyBytes.length == 32
                ? keyBytes
                : MessageDigest.getInstance("SHA-256").digest(keyBytes), "AES");
    }
}
