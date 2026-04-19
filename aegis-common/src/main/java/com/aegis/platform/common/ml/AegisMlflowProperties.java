package com.aegis.platform.common.ml;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "aegis.mlflow")
public class AegisMlflowProperties {

    private boolean enabled;
    private String trackingUri = "http://localhost:5000";
    private String experimentName = "aegis-fraud-intelligence";
    private String sourceBaseUri = "s3://aegis-models";
    private String apiTokenRef = "env:AEGIS_MLFLOW_TOKEN";
    private Duration requestTimeout = Duration.ofSeconds(5);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getTrackingUri() {
        return trackingUri;
    }

    public void setTrackingUri(String trackingUri) {
        this.trackingUri = trackingUri;
    }

    public String getExperimentName() {
        return experimentName;
    }

    public void setExperimentName(String experimentName) {
        this.experimentName = experimentName;
    }

    public String getSourceBaseUri() {
        return sourceBaseUri;
    }

    public void setSourceBaseUri(String sourceBaseUri) {
        this.sourceBaseUri = sourceBaseUri;
    }

    public String getApiTokenRef() {
        return apiTokenRef;
    }

    public void setApiTokenRef(String apiTokenRef) {
        this.apiTokenRef = apiTokenRef;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }
}
