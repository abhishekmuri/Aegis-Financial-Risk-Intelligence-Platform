package com.aegis.platform.common.secrets;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "aegis.secrets")
public class AegisSecretsProperties {

    private String mountedBasePath = "/var/run/aegis/secrets";
    private Duration cacheTtl = Duration.ofMinutes(5);

    public String getMountedBasePath() {
        return mountedBasePath;
    }

    public void setMountedBasePath(String mountedBasePath) {
        this.mountedBasePath = mountedBasePath;
    }

    public Duration getCacheTtl() {
        return cacheTtl;
    }

    public void setCacheTtl(Duration cacheTtl) {
        this.cacheTtl = cacheTtl;
    }
}
