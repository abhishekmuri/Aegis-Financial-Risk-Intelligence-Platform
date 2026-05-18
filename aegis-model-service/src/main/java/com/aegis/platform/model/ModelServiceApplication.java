package com.aegis.platform.model;

import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.ml.MlflowClient;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.IdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import com.aegis.platform.common.messaging.ReliableKafkaConsumerSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.aegis.platform.common.security.AegisAuthorities;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform",
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class
        }
)
public class ModelServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ModelServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/models")
class ModelController {

    private final ModelCatalogUseCase modelCatalogUseCase;

    ModelController(ModelCatalogUseCase modelCatalogUseCase) {
        this.modelCatalogUseCase = modelCatalogUseCase;
    }

    @GetMapping("/catalog")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.MODEL_READ + "')")
    Map<String, List<String>> catalog() {
        return modelCatalogUseCase.catalog();
    }

    @GetMapping("/versions")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.MODEL_READ + "')")
    List<ModelVersion> getVersions() {
        return modelCatalogUseCase.getVersions();
    }

    @GetMapping("/status/{modelName}")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.MODEL_READ + "')")
    ModelStatus getStatus(@PathVariable String modelName) {
        return modelCatalogUseCase.getStatus(modelName);
    }

    @PostMapping("/deploy")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.MODEL_DEPLOY + "')")
    ModelVersion deploy(@Valid @RequestBody DeployRequest request) {
        return modelCatalogUseCase.deploy(request.modelName(), request.version(), request.rolloutStrategy());
    }
}

interface ModelCatalogUseCase {
    Map<String, List<String>> catalog();

    List<ModelVersion> getVersions();

    ModelStatus getStatus(String modelName);

    ModelVersion deploy(String modelName, String version, String rolloutStrategy);
}

@Service
class DefaultModelCatalogService extends ReliableKafkaConsumerSupport<AegisEventContracts.ModelRolloutEvent>
        implements ModelCatalogUseCase {

    private final ModelRegistry modelRegistry;
    private final IdempotencyStore idempotencyStore;
    private final KafkaEventPublisher eventPublisher;

    DefaultModelCatalogService(ModelRegistry modelRegistry, IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher) {
        super(idempotencyStore);
        this.modelRegistry = modelRegistry;
        this.idempotencyStore = idempotencyStore;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public Map<String, List<String>> catalog() {
        return Map.of(
                "fraudStrategies", List.of(
                        "RuleBasedFraudScoringStrategy",
                        "AnomalyFraudScoringStrategy",
                        "MlFraudScoringStrategy",
                        "EnsembleFraudScoringStrategy"
                ),
                "decisionPolicies", List.of(
                        "EscalateDecisionPolicy",
                        "DeclineDecisionPolicy",
                        "HoldDecisionPolicy",
                        "ReviewDecisionPolicy",
                        "ApproveDecisionPolicy"
                ),
                "stressScenarios", List.of(
                        "MarketShockScenarioRunner",
                        "LiquidityShockScenarioRunner",
                        "CounterpartyFailureScenarioRunner",
                        "RegulatoryShockScenarioRunner",
                        "FraudWaveScenarioRunner"
                )
        );
    }

    @Override
    public List<ModelVersion> getVersions() {
        return modelRegistry.getAll();
    }

    @Override
    public ModelStatus getStatus(String modelName) {
        return modelRegistry.getStatus(modelName);
    }

    @Override
    public ModelVersion deploy(String modelName, String version, String rolloutStrategy) {
        ModelVersion deployed = new ModelVersion(modelName, version, "DEPLOYED", BigDecimal.ZERO, Instant.now(), rolloutStrategy);
        modelRegistry.register(deployed);
        AegisEventContracts.EventMetadata metadata = new AegisEventContracts.EventMetadata(
                java.util.UUID.randomUUID().toString(),
                modelName + ":" + version,
                Instant.now(),
                "aegis-model-service"
        );
        eventPublisher.publish(
                KafkaTopics.MODEL_ROLLOUT_EVENTS,
                modelName,
                new AegisEventContracts.ModelRolloutEvent(metadata, modelName, version, "DEPLOYED"),
                metadata
        );
        return deployed;
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.MODEL_ROLLOUT_EVENTS, groupId = "aegis-model-service-rollout")
    void onModelRollout(ConsumerRecord<String, AegisEventContracts.ModelRolloutEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) ->
                modelRegistry.register(new ModelVersion(
                        payload.modelName(),
                        payload.version(),
                        payload.rolloutState(),
                        BigDecimal.ZERO,
                        Instant.now(),
                        "event-driven"
                )));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.MODEL_DRIFT_EVENTS, groupId = "aegis-model-service-drift")
    void onModelDrift(ConsumerRecord<String, AegisEventContracts.ModelDriftEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.ModelDriftEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                modelRegistry.recordDrift(payload.modelName(), payload.driftScore(), payload.detail()));
    }
}

@Component
class ModelRegistry {
    private static final String VERSION_NAMESPACE = "model-version";
    private static final String STATUS_NAMESPACE = "model-status";

    private final Map<String, ModelVersion> versions = new ConcurrentHashMap<>();
    private final Map<String, ModelStatus> statuses = new ConcurrentHashMap<>();
    private final MlflowClient mlflowClient;
    private final DistributedStateCache distributedStateCache;

    ModelRegistry() {
        this(new com.aegis.platform.common.ml.NoOpMlflowClient(), null);
    }

    @Autowired
    ModelRegistry(MlflowClient mlflowClient, DistributedStateCache distributedStateCache) {
        this.mlflowClient = mlflowClient;
        this.distributedStateCache = distributedStateCache;
    }

    public void register(ModelVersion version) {
        versions.put(version.modelName(), version);
        ModelStatus status = new ModelStatus(version.modelName(), version.version(), version.status(), BigDecimal.ZERO, version.deployedAt());
        statuses.put(version.modelName(), status);
        cache(VERSION_NAMESPACE, version.modelName(), version);
        cache(STATUS_NAMESPACE, version.modelName(), status);
        mlflowClient.registerModelVersion(version.modelName(), version.version(), version.rolloutStrategy(), version.status());
    }

    public List<ModelVersion> getAll() {
        if (versions.isEmpty() && distributedStateCache != null) {
            statuses.keySet().forEach(this::getStatus);
        }
        return new java.util.ArrayList<>(versions.values());
    }

    public ModelStatus getStatus(String modelName) {
        ModelStatus cached = statuses.get(modelName);
        if (cached == null && distributedStateCache != null) {
            cached = distributedStateCache.get(STATUS_NAMESPACE, modelName, ModelStatus.class).orElse(null);
            if (cached != null) {
                statuses.put(modelName, cached);
            }
        }
        return statuses.getOrDefault(modelName,
                new ModelStatus(modelName, "unknown", "INACTIVE", BigDecimal.ONE, Instant.now()));
    }

    public void recordDrift(String modelName, BigDecimal driftScore, String detail) {
        ModelStatus status = statuses.compute(modelName, (name, current) -> new ModelStatus(
                name,
                current == null ? "unknown" : current.version(),
                driftScore.compareTo(BigDecimal.valueOf(0.25)) >= 0 ? "DRIFT_DETECTED" : "MONITORED",
                driftScore,
                Instant.now()
        ));
        cache(STATUS_NAMESPACE, modelName, status);
        mlflowClient.recordDrift(modelName, driftScore, detail);
    }

    private void cache(String namespace, String key, Object value) {
        if (distributedStateCache != null) {
            distributedStateCache.put(namespace, key, value);
        }
    }
}

record ModelVersion(
        @NotBlank String modelName,
        @NotBlank String version,
        @NotBlank String status,
        BigDecimal driftScore,
        Instant deployedAt,
        @NotBlank String rolloutStrategy
) {
}

record ModelStatus(
        @NotBlank String modelName,
        @NotBlank String version,
        @NotBlank String state,
        BigDecimal driftDetected,
        Instant lastUpdated
) {
}

record DeployRequest(
        @NotBlank String modelName,
        @NotBlank String version,
        @NotBlank String rolloutStrategy
) {
}
