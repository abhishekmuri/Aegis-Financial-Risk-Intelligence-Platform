package com.aegis.platform.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "aegis.tls")
public class AegisTlsProperties {

    private boolean enabled;
    private String keyStorePath;
    private String keyStoreType = "PKCS12";
    private String keyStorePasswordRef = "env:AEGIS_TLS_KEY_STORE_PASSWORD";
    private String trustStorePath;
    private String trustStoreType = "PKCS12";
    private String trustStorePasswordRef = "env:AEGIS_TLS_TRUST_STORE_PASSWORD";
    private Duration connectTimeout = Duration.ofSeconds(5);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getKeyStorePath() {
        return keyStorePath;
    }

    public void setKeyStorePath(String keyStorePath) {
        this.keyStorePath = keyStorePath;
    }

    public String getKeyStoreType() {
        return keyStoreType;
    }

    public void setKeyStoreType(String keyStoreType) {
        this.keyStoreType = keyStoreType;
    }

    public String getKeyStorePasswordRef() {
        return keyStorePasswordRef;
    }

    public void setKeyStorePasswordRef(String keyStorePasswordRef) {
        this.keyStorePasswordRef = keyStorePasswordRef;
    }

    public String getTrustStorePath() {
        return trustStorePath;
    }

    public void setTrustStorePath(String trustStorePath) {
        this.trustStorePath = trustStorePath;
    }

    public String getTrustStoreType() {
        return trustStoreType;
    }

    public void setTrustStoreType(String trustStoreType) {
        this.trustStoreType = trustStoreType;
    }

    public String getTrustStorePasswordRef() {
        return trustStorePasswordRef;
    }

    public void setTrustStorePasswordRef(String trustStorePasswordRef) {
        this.trustStorePasswordRef = trustStorePasswordRef;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }
}
