package com.aegis.platform.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "aegis.gateway.rate-limit")
public class GatewayRateLimitProperties {

    private boolean enabled = true;
    private long capacity = 120;
    private long refillTokens = 120;
    private Duration refillPeriod = Duration.ofMinutes(1);
    private long anonymousCapacity = 30;
    private List<String> exemptPaths = new ArrayList<>(List.of("/actuator/health", "/actuator/info", "/error"));

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public long getCapacity() {
        return capacity;
    }

    public void setCapacity(long capacity) {
        this.capacity = capacity;
    }

    public long getRefillTokens() {
        return refillTokens;
    }

    public void setRefillTokens(long refillTokens) {
        this.refillTokens = refillTokens;
    }

    public Duration getRefillPeriod() {
        return refillPeriod;
    }

    public void setRefillPeriod(Duration refillPeriod) {
        this.refillPeriod = refillPeriod;
    }

    public long getAnonymousCapacity() {
        return anonymousCapacity;
    }

    public void setAnonymousCapacity(long anonymousCapacity) {
        this.anonymousCapacity = anonymousCapacity;
    }

    public List<String> getExemptPaths() {
        return exemptPaths;
    }

    public void setExemptPaths(List<String> exemptPaths) {
        this.exemptPaths = exemptPaths;
    }
}
