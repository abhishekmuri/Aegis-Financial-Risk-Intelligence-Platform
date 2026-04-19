package com.aegis.platform.common.ml;

import com.aegis.platform.common.secrets.SecretResolver;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;

public class HttpMlflowClient implements MlflowClient {

    private static final Logger log = LoggerFactory.getLogger(HttpMlflowClient.class);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final AegisMlflowProperties properties;
    private final SecretResolver secretResolver;

    public HttpMlflowClient(
            HttpClient httpClient,
            ObjectMapper objectMapper,
            AegisMlflowProperties properties,
            SecretResolver secretResolver
    ) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.secretResolver = secretResolver;
    }

    @Override
    public void registerModelVersion(String modelName, String version, String rolloutStrategy, String deploymentState) {
        post("/api/2.0/mlflow/registered-models/create", Map.of("name", modelName), true);

        Map<String, Object> tags = new HashMap<>();
        tags.put("rollout_strategy", rolloutStrategy);
        tags.put("deployment_state", deploymentState);
        tags.put("experiment_name", properties.getExperimentName());

        post("/api/2.0/mlflow/model-versions/create", Map.of(
                "name", modelName,
                "source", properties.getSourceBaseUri() + "/" + modelName + "/" + version,
                "run_id", modelName + "-" + version,
                "tags", tags.entrySet().stream()
                        .map(entry -> Map.of("key", entry.getKey(), "value", String.valueOf(entry.getValue())))
                        .toList()
        ), false);

        post("/api/2.0/mlflow/model-versions/transition-stage", Map.of(
                "name", modelName,
                "version", version,
                "stage", "DEPLOYED",
                "archive_existing_versions", true
        ), false);
    }

    @Override
    public void recordDrift(String modelName, BigDecimal driftScore, String detail) {
        post("/api/2.0/mlflow/registered-models/set-tag", Map.of(
                "name", modelName,
                "key", "drift-score",
                "value", driftScore.toPlainString()
        ), false);
        post("/api/2.0/mlflow/registered-models/set-tag", Map.of(
                "name", modelName,
                "key", "drift-detail",
                "value", detail
        ), false);
    }

    private void post(String path, Map<String, Object> payload, boolean ignoreConflict) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getTrackingUri() + path))
                    .timeout(properties.getRequestTimeout())
                    .header("Content-Type", "application/json");

            String apiToken = secretResolver.resolve(properties.getApiTokenRef()).orElse("");
            if (StringUtils.hasText(apiToken)) {
                builder.header("Authorization", "Bearer " + apiToken);
            }

            HttpRequest request = builder.POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload))).build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return;
            }
            if (ignoreConflict && response.statusCode() == 409) {
                return;
            }
            log.warn("MLflow call to {} returned status {} body={}", path, response.statusCode(), response.body());
        } catch (Exception ex) {
            log.warn("Unable to publish model metadata to MLflow path {}", path, ex);
        }
    }
}
