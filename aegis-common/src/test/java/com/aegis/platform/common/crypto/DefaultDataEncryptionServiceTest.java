package com.aegis.platform.common.crypto;

import com.aegis.platform.common.secrets.SecretResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultDataEncryptionServiceTest {

    @Test
    void encryptsAndDecryptsSensitiveValues() {
        AegisEncryptionProperties properties = new AegisEncryptionProperties();
        properties.setDataKeyRef("literal:base64:MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        DefaultDataEncryptionService service = new DefaultDataEncryptionService(properties, new LiteralSecretResolver());

        String plaintext = "4111111111111111";
        String ciphertext = service.encrypt(plaintext);

        assertNotEquals(plaintext, ciphertext);
        assertTrue(ciphertext.startsWith("enc:v1:"));
        assertEquals(plaintext, service.decrypt(ciphertext));
    }

    private static final class LiteralSecretResolver implements SecretResolver {
        @Override
        public java.util.Optional<String> resolve(String reference) {
            if (reference.startsWith("literal:")) {
                return java.util.Optional.of(reference.substring("literal:".length()));
            }
            return java.util.Optional.empty();
        }
    }
}
