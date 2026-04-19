package com.aegis.platform.common.ml;

import java.math.BigDecimal;

public class NoOpMlflowClient implements MlflowClient {

    @Override
    public void registerModelVersion(String modelName, String version, String rolloutStrategy, String deploymentState) {
    }

    @Override
    public void recordDrift(String modelName, BigDecimal driftScore, String detail) {
    }
}
