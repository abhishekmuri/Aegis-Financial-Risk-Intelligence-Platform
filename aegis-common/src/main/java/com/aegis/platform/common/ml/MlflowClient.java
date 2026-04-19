package com.aegis.platform.common.ml;

import java.math.BigDecimal;

public interface MlflowClient {

    void registerModelVersion(String modelName, String version, String rolloutStrategy, String deploymentState);

    void recordDrift(String modelName, BigDecimal driftScore, String detail);
}
