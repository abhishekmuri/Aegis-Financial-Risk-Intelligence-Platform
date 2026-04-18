package com.aegis.platform.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "aegis.security")
public class AegisSecurityProperties {

    private boolean enabled = true;
    private List<String> publicPaths = new ArrayList<>(List.of("/actuator/health", "/actuator/info", "/error"));
    private final OAuth2 oauth2 = new OAuth2();
    private final MutualTls mtls = new MutualTls();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }

    public OAuth2 getOauth2() {
        return oauth2;
    }

    public MutualTls getMtls() {
        return mtls;
    }

    public static class OAuth2 {
        private boolean enabled = true;
        private String issuer = "aegis-platform";
        private String audience = "aegis-services";
        private String algorithm = "HS256";
        private String secretRef = "env:AEGIS_JWT_SECRET";
        private String publicKeyRef = "env:AEGIS_JWT_PUBLIC_KEY";
        private long clockSkewSeconds = 60;
        private List<String> requiredScopes = new ArrayList<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getAudience() {
            return audience;
        }

        public void setAudience(String audience) {
            this.audience = audience;
        }

        public String getAlgorithm() {
            return algorithm;
        }

        public void setAlgorithm(String algorithm) {
            this.algorithm = algorithm;
        }

        public String getSecretRef() {
            return secretRef;
        }

        public void setSecretRef(String secretRef) {
            this.secretRef = secretRef;
        }

        public String getPublicKeyRef() {
            return publicKeyRef;
        }

        public void setPublicKeyRef(String publicKeyRef) {
            this.publicKeyRef = publicKeyRef;
        }

        public long getClockSkewSeconds() {
            return clockSkewSeconds;
        }

        public void setClockSkewSeconds(long clockSkewSeconds) {
            this.clockSkewSeconds = clockSkewSeconds;
        }

        public List<String> getRequiredScopes() {
            return requiredScopes;
        }

        public void setRequiredScopes(List<String> requiredScopes) {
            this.requiredScopes = requiredScopes;
        }
    }

    public static class MutualTls {
        private boolean enabled;
        private boolean required;
        private List<String> allowedSubjectCnPrefixes = new ArrayList<>(List.of("aegis-"));
        private List<String> allowedIssuers = new ArrayList<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public boolean isRequired() {
            return required;
        }

        public void setRequired(boolean required) {
            this.required = required;
        }

        public List<String> getAllowedSubjectCnPrefixes() {
            return allowedSubjectCnPrefixes;
        }

        public void setAllowedSubjectCnPrefixes(List<String> allowedSubjectCnPrefixes) {
            this.allowedSubjectCnPrefixes = allowedSubjectCnPrefixes;
        }

        public List<String> getAllowedIssuers() {
            return allowedIssuers;
        }

        public void setAllowedIssuers(List<String> allowedIssuers) {
            this.allowedIssuers = allowedIssuers;
        }
    }
}
