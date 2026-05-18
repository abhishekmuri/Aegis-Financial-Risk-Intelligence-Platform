package com.aegis.platform.common.security;

import com.aegis.platform.common.secrets.SecretResolver;
import org.springframework.boot.json.JsonParser;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class JwtTokenService {

    private static final JsonParser JSON_PARSER = JsonParserFactory.getJsonParser();

    private final AegisSecurityProperties securityProperties;
    private final SecretResolver secretResolver;

    public JwtTokenService(AegisSecurityProperties securityProperties, SecretResolver secretResolver) {
        this.securityProperties = securityProperties;
        this.secretResolver = secretResolver;
    }

    public AegisAuthenticatedPrincipal authenticate(String token) {
        if (!StringUtils.hasText(token)) {
            throw new JwtAuthenticationException("Missing bearer token");
        }

        String[] segments = token.split("\\.");
        if (segments.length != 3) {
            throw new JwtAuthenticationException("Malformed JWT");
        }

        Map<String, Object> header = parseJson(decodeSegment(segments[0]));
        Map<String, Object> claims = parseJson(decodeSegment(segments[1]));
        String algorithm = stringClaim(header, "alg");
        validateAlgorithm(algorithm);
        verifySignature(algorithm, segments[0] + "." + segments[1], segments[2]);
        validateClaims(claims);

        Instant expiresAt = instantClaim(claims, "exp");
        Set<String> normalizedRoles = AegisRoleEntitlements.normalizeRoles(extractRoles(claims));
        Set<String> explicitEntitlements = AegisRoleEntitlements.normalizeEntitlements(extractEntitlements(claims));
        Set<String> derivedEntitlements = AegisRoleEntitlements.entitlementsForRoles(normalizedRoles);
        Set<String> effectiveEntitlements = new LinkedHashSet<>(explicitEntitlements);
        effectiveEntitlements.addAll(derivedEntitlements);
        return new AegisAuthenticatedPrincipal(
                stringClaim(claims, "sub"),
                extractScopes(claims),
                normalizedRoles,
                Set.copyOf(effectiveEntitlements),
                expiresAt,
                stringClaim(claims, "jti")
        );
    }

    private Map<String, Object> parseJson(String json) {
        return JSON_PARSER.parseMap(json);
    }

    private String decodeSegment(String segment) {
        return new String(Base64.getUrlDecoder().decode(segment), StandardCharsets.UTF_8);
    }

    private void validateAlgorithm(String tokenAlgorithm) {
        String configured = securityProperties.getOauth2().getAlgorithm();
        if (!StringUtils.hasText(tokenAlgorithm) || !tokenAlgorithm.equalsIgnoreCase(configured)) {
            throw new JwtAuthenticationException("Unexpected JWT algorithm");
        }
    }

    private void verifySignature(String algorithm, String signingInput, String signatureSegment) {
        byte[] signature = Base64.getUrlDecoder().decode(signatureSegment);
        byte[] data = signingInput.getBytes(StandardCharsets.UTF_8);
        try {
            if (algorithm.startsWith("HS")) {
                Mac mac = Mac.getInstance(hmacAlgorithm(algorithm));
                mac.init(new SecretKeySpec(hmacSecret(), hmacAlgorithm(algorithm)));
                if (!MessageDigest.isEqual(mac.doFinal(data), signature)) {
                    throw new JwtAuthenticationException("JWT signature validation failed");
                }
                return;
            }
            if (algorithm.startsWith("RS")) {
                Signature verifier = Signature.getInstance(rsaAlgorithm(algorithm));
                verifier.initVerify(rsaPublicKey());
                verifier.update(data);
                if (!verifier.verify(signature)) {
                    throw new JwtAuthenticationException("JWT signature validation failed");
                }
                return;
            }
        } catch (JwtAuthenticationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new JwtAuthenticationException("Unable to validate JWT signature", ex);
        }
        throw new JwtAuthenticationException("Unsupported JWT algorithm");
    }

    private void validateClaims(Map<String, Object> claims) {
        Instant now = Instant.now();
        long skewSeconds = securityProperties.getOauth2().getClockSkewSeconds();
        Instant exp = instantClaim(claims, "exp");
        if (exp != null && now.isAfter(exp.plusSeconds(skewSeconds))) {
            throw new JwtAuthenticationException("JWT has expired");
        }

        Instant nbf = instantClaim(claims, "nbf");
        if (nbf != null && now.plusSeconds(skewSeconds).isBefore(nbf)) {
            throw new JwtAuthenticationException("JWT is not yet valid");
        }

        String issuer = securityProperties.getOauth2().getIssuer();
        if (StringUtils.hasText(issuer) && !issuer.equals(stringClaim(claims, "iss"))) {
            throw new JwtAuthenticationException("Unexpected JWT issuer");
        }

        String audience = securityProperties.getOauth2().getAudience();
        if (StringUtils.hasText(audience) && !audiences(claims).contains(audience)) {
            throw new JwtAuthenticationException("Unexpected JWT audience");
        }

        if (!StringUtils.hasText(stringClaim(claims, "sub"))) {
            throw new JwtAuthenticationException("JWT subject is required");
        }
    }

    private Set<String> extractScopes(Map<String, Object> claims) {
        Set<String> scopes = new LinkedHashSet<>();
        Object scopeClaim = claims.get("scope");
        if (scopeClaim instanceof String scopeText) {
            for (String scope : scopeText.split("\\s+")) {
                if (StringUtils.hasText(scope)) {
                    scopes.add(scope);
                }
            }
        }
        Object scpClaim = claims.get("scp");
        if (scpClaim instanceof Collection<?> scopeCollection) {
            scopeCollection.stream().map(String::valueOf).filter(StringUtils::hasText).forEach(scopes::add);
        }
        return Set.copyOf(scopes);
    }

    private Set<String> extractRoles(Map<String, Object> claims) {
        Set<String> roles = new LinkedHashSet<>();
        Object rolesClaim = claims.get("roles");
        if (rolesClaim instanceof Collection<?> roleCollection) {
            roleCollection.stream().map(String::valueOf).filter(StringUtils::hasText).forEach(roles::add);
        }
        Object realmAccess = claims.get("realm_access");
        if (realmAccess instanceof Map<?, ?> realmAccessMap) {
            Object realmRoles = realmAccessMap.get("roles");
            if (realmRoles instanceof Collection<?> roleCollection) {
                roleCollection.stream().map(String::valueOf).filter(StringUtils::hasText).forEach(roles::add);
            }
        }
        return Set.copyOf(roles);
    }

    private Set<String> extractEntitlements(Map<String, Object> claims) {
        Set<String> entitlements = new LinkedHashSet<>();
        collectValues(claims.get("entitlements"), entitlements);
        collectValues(claims.get("permissions"), entitlements);
        collectValues(claims.get("authorities"), entitlements);
        Object authorization = claims.get("authorization");
        if (authorization instanceof Map<?, ?> authorizationMap) {
            collectValues(authorizationMap.get("permissions"), entitlements);
            collectValues(authorizationMap.get("entitlements"), entitlements);
        }
        return Set.copyOf(entitlements);
    }

    private void collectValues(Object candidate, Set<String> values) {
        if (candidate instanceof String text && StringUtils.hasText(text)) {
            for (String token : text.split("[,\\s]+")) {
                if (StringUtils.hasText(token)) {
                    values.add(token);
                }
            }
            return;
        }
        if (candidate instanceof Collection<?> collection) {
            collection.stream().map(String::valueOf).filter(StringUtils::hasText).forEach(values::add);
        }
    }

    private List<String> audiences(Map<String, Object> claims) {
        List<String> audiences = new ArrayList<>();
        Object aud = claims.get("aud");
        if (aud instanceof String audString && StringUtils.hasText(audString)) {
            audiences.add(audString);
        }
        if (aud instanceof Collection<?> audCollection) {
            audCollection.stream().map(String::valueOf).filter(StringUtils::hasText).forEach(audiences::add);
        }
        return audiences;
    }

    private Instant instantClaim(Map<String, Object> claims, String name) {
        Object raw = claims.get(name);
        if (raw instanceof Number number) {
            return Instant.ofEpochSecond(number.longValue());
        }
        if (raw instanceof String text && StringUtils.hasText(text)) {
            return Instant.ofEpochSecond(Long.parseLong(text));
        }
        return null;
    }

    private String stringClaim(Map<String, Object> claims, String name) {
        Object raw = claims.get(name);
        return raw == null ? null : String.valueOf(raw);
    }

    private byte[] hmacSecret() {
        String secret = secretResolver.resolveRequired(securityProperties.getOauth2().getSecretRef());
        return deriveKeyMaterial(secret);
    }

    private PublicKey rsaPublicKey() throws Exception {
        String pem = secretResolver.resolveRequired(securityProperties.getOauth2().getPublicKeyRef());
        String normalized = pem
                .replace("-----BEGIN PUBLIC KEY-----", "")
                .replace("-----END PUBLIC KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] der = Base64.getDecoder().decode(normalized);
        return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
    }

    private byte[] deriveKeyMaterial(String secret) {
        String candidate = secret;
        if (candidate.startsWith("base64:")) {
            return Base64.getDecoder().decode(candidate.substring("base64:".length()));
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(candidate);
            if (decoded.length == 16 || decoded.length == 24 || decoded.length == 32) {
                return decoded;
            }
        } catch (IllegalArgumentException ignored) {
        }
        try {
            return MessageDigest.getInstance("SHA-256").digest(candidate.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new JwtAuthenticationException("Unable to derive JWT key material", ex);
        }
    }

    private String hmacAlgorithm(String jwtAlgorithm) {
        return switch (jwtAlgorithm) {
            case "HS256" -> "HmacSHA256";
            case "HS384" -> "HmacSHA384";
            case "HS512" -> "HmacSHA512";
            default -> throw new JwtAuthenticationException("Unsupported HMAC algorithm");
        };
    }

    private String rsaAlgorithm(String jwtAlgorithm) {
        return switch (jwtAlgorithm) {
            case "RS256" -> "SHA256withRSA";
            case "RS384" -> "SHA384withRSA";
            case "RS512" -> "SHA512withRSA";
            default -> throw new JwtAuthenticationException("Unsupported RSA algorithm");
        };
    }
}
