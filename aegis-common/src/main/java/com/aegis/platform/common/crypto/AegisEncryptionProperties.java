package com.aegis.platform.common.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "aegis.encryption")
public class AegisEncryptionProperties {

    private boolean enabled = true;
    private String dataKeyRef = "env:AEGIS_DATA_ENCRYPTION_KEY";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getDataKeyRef() {
        return dataKeyRef;
    }

    public void setDataKeyRef(String dataKeyRef) {
        this.dataKeyRef = dataKeyRef;
    }
}
