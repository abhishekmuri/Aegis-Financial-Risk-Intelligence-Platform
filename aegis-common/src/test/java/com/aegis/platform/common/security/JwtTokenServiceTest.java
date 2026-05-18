package com.aegis.platform.common.security;

import com.aegis.platform.common.secrets.SecretResolver;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenServiceTest {

    private static final String HMAC_SECRET = "base64:MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Test
    void authenticatesValidHs256Token() throws Exception {
        AegisSecurityProperties properties = new AegisSecurityProperties();
        properties.getOauth2().setSecretRef("literal:" + HMAC_SECRET);

        JwtTokenService service = new JwtTokenService(properties, new LiteralSecretResolver());
        String token = createHs256Token(HMAC_SECRET, """
                {"sub":"demo-user","iss":"aegis-platform","aud":"aegis-services","exp":%d,"jti":"token-123","scope":"fraud.read risk.read","roles":["ANALYST"]}
                """.formatted(Instant.now().plusSeconds(300).getEpochSecond()));

        AegisAuthenticatedPrincipal principal = service.authenticate(token);

        assertEquals("demo-user", principal.subject());
        assertTrue(principal.scopes().contains("fraud.read"));
        assertTrue(principal.roles().contains("ANALYST"));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        AegisSecurityProperties properties = new AegisSecurityProperties();
        properties.getOauth2().setSecretRef("literal:" + HMAC_SECRET);
        JwtTokenService service = new JwtTokenService(properties, new LiteralSecretResolver());
        String token = createHs256Token(HMAC_SECRET, """
                {"sub":"demo-user","iss":"aegis-platform","aud":"aegis-services","exp":%d,"jti":"token-expired"}
                """.formatted(Instant.now().minusSeconds(600).getEpochSecond()));

        assertThrows(JwtAuthenticationException.class, () -> service.authenticate(token));
    }

    @Test
    void derivesEntitlementsFromPlatformRolesAndExplicitPermissions() throws Exception {
        AegisSecurityProperties properties = new AegisSecurityProperties();
        properties.getOauth2().setSecretRef("literal:" + HMAC_SECRET);

        JwtTokenService service = new JwtTokenService(properties, new LiteralSecretResolver());
        String token = createHs256Token(HMAC_SECRET, """
                {"sub":"operator","iss":"aegis-platform","aud":"aegis-services","exp":%d,"jti":"token-entitlements","scope":"platform.api","roles":["gateway-observer"],"permissions":["decision.read"]}
                """.formatted(Instant.now().plusSeconds(300).getEpochSecond()));

        AegisAuthenticatedPrincipal principal = service.authenticate(token);

        assertTrue(principal.roles().contains("GATEWAY_OBSERVER"));
        assertTrue(principal.entitlements().contains("GATEWAY_READ"));
        assertTrue(principal.entitlements().contains("DECISION_READ"));
    }

    private String createHs256Token(String secret, String claimsJson) throws Exception {
        String header = base64UrlEncode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String claims = base64UrlEncode(claimsJson.strip());
        String signingInput = header + "." + claims;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(secret.substring("base64:".length())), "HmacSHA256"));
        String signature = Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
        return signingInput + "." + signature;
    }

    private String base64UrlEncode(String json) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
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
