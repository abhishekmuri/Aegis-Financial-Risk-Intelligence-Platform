package com.aegis.platform.alert;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.IdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import com.aegis.platform.common.messaging.ReliableKafkaConsumerSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform",
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class
        }
)
public class AlertServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlertServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/alerts")
class AlertController {

    private final AlertUseCase alertUseCase;

    AlertController(AlertUseCase alertUseCase) {
        this.alertUseCase = alertUseCase;
    }

    @PostMapping
    AegisDomainModels.Alert create(@Valid @RequestBody AlertRequest request) {
        return alertUseCase.create(request.entityId(), request.entityType(), request.severity(), request.message());
    }

    @GetMapping("/{alertId}")
    AegisDomainModels.Alert getAlert(@PathVariable UUID alertId) {
        return alertUseCase.getAlert(alertId);
    }

    @PatchMapping("/{alertId}/acknowledge")
    AegisDomainModels.Alert acknowledge(@PathVariable UUID alertId) {
        return alertUseCase.acknowledge(alertId);
    }
}

interface AlertUseCase {
    AegisDomainModels.Alert create(UUID entityId, String entityType, AegisEnums.AlertSeverity severity, String message);

    AegisDomainModels.Alert getAlert(UUID alertId);

    AegisDomainModels.Alert acknowledge(UUID alertId);
}

@Service
class DefaultAlertService extends ReliableKafkaConsumerSupport<AegisEventContracts.FraudDecisionEvent>
        implements AlertUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultAlertService.class);

    private final KafkaEventPublisher eventPublisher;
    private final IdempotencyStore idempotencyStore;
    private final Map<UUID, AegisDomainModels.Alert> alertStore = new ConcurrentHashMap<>();

    DefaultAlertService(IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher) {
        super(idempotencyStore);
        this.idempotencyStore = idempotencyStore;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public AegisDomainModels.Alert create(UUID entityId, String entityType, AegisEnums.AlertSeverity severity, String message) {
        AegisDomainModels.Alert alert = new AegisDomainModels.Alert(UUID.randomUUID(), entityId, entityType, severity, message, Instant.now(), false);
        alertStore.put(alert.alertId(), alert);
        logger.info("Alert created: {} for {} with severity {}", alert.alertId(), entityId, severity);
        return alert;
    }

    @Override
    public AegisDomainModels.Alert getAlert(UUID alertId) {
        AegisDomainModels.Alert alert = alertStore.get(alertId);
        if (alert != null) {
            logger.debug("Alert lookup cache hit for alertId {}", alertId);
            return alert;
        }
        logger.warn("Alert lookup cache miss for alertId {}", alertId);
        return new AegisDomainModels.Alert(alertId, UUID.randomUUID(), "UNKNOWN", AegisEnums.AlertSeverity.INFO, 
                "Alert not found in store", Instant.now(), true);
    }

    @Override
    public AegisDomainModels.Alert acknowledge(UUID alertId) {
        AegisDomainModels.Alert current = alertStore.get(alertId);
        if (current == null) {
            logger.warn("Attempt to acknowledge non-existent alert {}", alertId);
            return new AegisDomainModels.Alert(alertId, UUID.randomUUID(), "UNKNOWN", AegisEnums.AlertSeverity.INFO,
                    "Alert not found in store", Instant.now(), true);
        }
        AegisDomainModels.Alert acknowledged = new AegisDomainModels.Alert(
                current.alertId(), 
                current.entityId(), 
                current.entityType(), 
                current.severity(), 
                current.message(), 
                current.createdAt(), 
                true
        );
        alertStore.put(alertId, acknowledged);
        logger.info("Alert acknowledged: {}", alertId);
        return acknowledged;
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_DECISION, groupId = "aegis-alert-service")
    void onDecision(ConsumerRecord<String, AegisEventContracts.FraudDecisionEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            if (payload.decision().decisionStatus() == AegisEnums.DecisionStatus.APPROVE) {
                return;
            }
            AegisDomainModels.Alert alert = create(
                    payload.transactionId(),
                    "TRANSACTION",
                    switch (payload.decision().decisionStatus()) {
                        case ESCALATE, DECLINE -> AegisEnums.AlertSeverity.CRITICAL;
                        case HOLD -> AegisEnums.AlertSeverity.HIGH;
                        default -> AegisEnums.AlertSeverity.WARNING;
                    },
                    "Decision engine returned " + payload.decision().decisionStatus() + " for transaction " + payload.transactionId()
            );
            publish(alert, correlationId, idempotencyKey);
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.STRESS_SCENARIO_RESULT, groupId = "aegis-alert-service-stress")
    void onStressResult(ConsumerRecord<String, AegisEventContracts.StressScenarioResultEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.StressScenarioResultEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) -> {
            if (payload.stressResult().stressLevel() == AegisEnums.StressLevel.BASELINE) {
                return;
            }
            AegisDomainModels.Alert alert = create(
                    payload.stressResult().portfolioId(),
                    "PORTFOLIO",
                    payload.stressResult().stressLevel() == AegisEnums.StressLevel.SEVERE
                            ? AegisEnums.AlertSeverity.CRITICAL
                            : AegisEnums.AlertSeverity.HIGH,
                    payload.stressResult().summary()
            );
            publish(alert, correlationId, idempotencyKey);
        });
    }

    private void publish(AegisDomainModels.Alert alert, String correlationId, String idempotencyKey) {
        AegisEventContracts.EventMetadata metadata = new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-alert-service");
        eventPublisher.publish(KafkaTopics.FRAUD_ALERTS, alert.alertId().toString(), new AegisEventContracts.AlertEvent(metadata, alert), metadata);
        eventPublisher.publish(KafkaTopics.AUDIT_EVENTS, alert.alertId().toString(),
                new AegisEventContracts.AuditEvent(metadata, "ALERT", alert.alertId(), "CREATED", alert.message()), metadata);
    }
}

record AlertRequest(
        @NotNull UUID entityId,
        @NotNull String entityType,
        @NotNull AegisEnums.AlertSeverity severity,
        @NotNull String message
) {
}
