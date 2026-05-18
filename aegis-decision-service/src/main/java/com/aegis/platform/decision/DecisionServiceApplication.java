package com.aegis.platform.decision;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.aegis.platform.common.security.AegisAuthorities;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform"
)
public class DecisionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DecisionServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/decisions")
class DecisionController {

    private final DecisionUseCase decisionUseCase;

    DecisionController(DecisionUseCase decisionUseCase) {
        this.decisionUseCase = decisionUseCase;
    }

    @PostMapping("/evaluate")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.DECISION_EVALUATE + "')")
    AegisDomainModels.Decision evaluate(@Valid @RequestBody DecisionRequest request) {
        return decisionUseCase.evaluate(request.fraudScore(), request.stressLevel());
    }

    @GetMapping("/{transactionId}")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.DECISION_READ + "')")
    AegisDomainModels.Decision getDecision(@PathVariable UUID transactionId) {
        return decisionUseCase.getDecision(transactionId);
    }
}

interface DecisionUseCase {
    AegisDomainModels.Decision evaluate(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel);

    AegisDomainModels.Decision getDecision(UUID transactionId);
}

@Service
class DefaultDecisionEngine extends ReliableKafkaConsumerSupport<AegisEventContracts.FraudScoreResultEvent>
        implements DecisionUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultDecisionEngine.class);

    private final List<DecisionPolicy> policies;
    private final KafkaEventPublisher eventPublisher;
    private final IdempotencyStore idempotencyStore;
    private final DecisionStateStore decisionStateStore;

    DefaultDecisionEngine(
            IdempotencyStore idempotencyStore,
            List<DecisionPolicy> policies,
            KafkaEventPublisher eventPublisher
    ) {
        this(idempotencyStore, policies, eventPublisher, new InMemoryDecisionStateStore());
    }

    @Autowired
    DefaultDecisionEngine(
            IdempotencyStore idempotencyStore,
            List<DecisionPolicy> policies,
            KafkaEventPublisher eventPublisher,
            DecisionStateStore decisionStateStore
    ) {
        super(idempotencyStore);
        this.idempotencyStore = idempotencyStore;
        this.policies = policies.stream().sorted(Comparator.comparing(DecisionPolicy::priority)).toList();
        this.eventPublisher = eventPublisher;
        this.decisionStateStore = decisionStateStore;
    }

    @Override
    public AegisDomainModels.Decision evaluate(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return policies.stream()
                .filter(policy -> policy.matches(fraudScore, stressLevel))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No decision policy matched"))
                .decide(fraudScore, stressLevel);
    }

    @Override
    public AegisDomainModels.Decision getDecision(UUID transactionId) {
        Optional<AegisDomainModels.Decision> decision = decisionStateStore.findDecision(transactionId);
        if (decision.isPresent()) {
            logger.debug("Decision lookup resolved for transaction {}", transactionId);
            return decision.get();
        }
        logger.warn("Decision lookup miss for transaction {}", transactionId);
        // Return a safe default REVIEW decision with audit trail
        return new AegisDomainModels.Decision(
                transactionId,
                AegisEnums.DecisionStatus.REVIEW,
                AegisEnums.RiskLevel.MEDIUM,
                AegisEnums.StressLevel.BASELINE,
                "cache-miss-safe-review",
                "No cached decision found; defaulting to manual review for safety",
                Instant.now()
        );
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_SCORE_RESULT, groupId = "aegis-decision-service")
    void onFraudScore(ConsumerRecord<String, AegisEventContracts.FraudScoreResultEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            UUID portfolioId = portfolioIdFor(payload.accountId());
            AegisEnums.StressLevel stressLevel = decisionStateStore.findStressLevel(portfolioId);
            AegisDomainModels.Decision decision = evaluate(payload.fraudScore(), stressLevel);
            decisionStateStore.saveDecision(decision);
            AegisEventContracts.EventMetadata metadata =
                    new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-decision-service");
            eventPublisher.publish(
                    KafkaTopics.FRAUD_DECISION,
                    payload.transactionId().toString(),
                    new AegisEventContracts.FraudDecisionEvent(
                            metadata,
                            payload.transactionId(),
                            payload.customerId(),
                            payload.accountId(),
                            payload.merchantId(),
                            decision
                    ),
                    metadata
            );
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.STRESS_SCENARIO_RESULT, groupId = "aegis-decision-service-stress")
    void onStressScenarioResult(ConsumerRecord<String, AegisEventContracts.StressScenarioResultEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.StressScenarioResultEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                decisionStateStore.saveStressLevel(payload.stressResult().portfolioId(), payload.stressResult().stressLevel()));
    }

    private UUID portfolioIdFor(UUID accountId) {
        return UUID.nameUUIDFromBytes(accountId.toString().getBytes(StandardCharsets.UTF_8));
    }
}

interface DecisionPolicy {
    int priority();

    boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel);

    AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel);
}

abstract class BaseDecisionPolicy implements DecisionPolicy {

    protected AegisDomainModels.Decision decision(
            AegisDomainModels.FraudScore fraudScore,
            AegisEnums.StressLevel stressLevel,
            AegisEnums.DecisionStatus decisionStatus,
            AegisEnums.RiskLevel riskLevel,
            String policyName,
            String rationale
    ) {
        return new AegisDomainModels.Decision(
                fraudScore.transactionId(),
                decisionStatus,
                riskLevel,
                stressLevel,
                policyName,
                rationale,
                Instant.now()
        );
    }
}

@Component
class EscalateDecisionPolicy extends BaseDecisionPolicy {

    @Override
    public int priority() {
        return 1;
    }

    @Override
    public boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return fraudScore.score().compareTo(BigDecimal.valueOf(0.97)) >= 0
                || (fraudScore.riskLevel() == AegisEnums.RiskLevel.CRITICAL && stressLevel == AegisEnums.StressLevel.SEVERE);
    }

    @Override
    public AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return decision(fraudScore, stressLevel, AegisEnums.DecisionStatus.ESCALATE, AegisEnums.RiskLevel.CRITICAL,
                "escalate-policy", "Critical fraud risk under severe stress requires senior escalation");
    }
}

@Component
class DeclineDecisionPolicy extends BaseDecisionPolicy {

    @Override
    public int priority() {
        return 2;
    }

    @Override
    public boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return fraudScore.score().compareTo(BigDecimal.valueOf(0.85)) >= 0
                || (stressLevel == AegisEnums.StressLevel.SEVERE && fraudScore.score().compareTo(BigDecimal.valueOf(0.72)) >= 0);
    }

    @Override
    public AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return decision(fraudScore, stressLevel, AegisEnums.DecisionStatus.DECLINE, AegisEnums.RiskLevel.CRITICAL,
                "decline-policy", "Fraud score breached decline threshold");
    }
}

@Component
class HoldDecisionPolicy extends BaseDecisionPolicy {

    @Override
    public int priority() {
        return 3;
    }

    @Override
    public boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return stressLevel == AegisEnums.StressLevel.SEVERE
                && fraudScore.score().compareTo(BigDecimal.valueOf(0.60)) >= 0;
    }

    @Override
    public AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return decision(fraudScore, stressLevel, AegisEnums.DecisionStatus.HOLD, AegisEnums.RiskLevel.HIGH,
                "hold-policy", "Operational hold placed while portfolio stress state remains severe");
    }
}

@Component
class ReviewDecisionPolicy extends BaseDecisionPolicy {

    @Override
    public int priority() {
        return 4;
    }

    @Override
    public boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return fraudScore.score().compareTo(BigDecimal.valueOf(0.48)) >= 0
                || fraudScore.riskLevel() == AegisEnums.RiskLevel.HIGH
                || stressLevel == AegisEnums.StressLevel.ELEVATED;
    }

    @Override
    public AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return decision(fraudScore, stressLevel, AegisEnums.DecisionStatus.REVIEW, AegisEnums.RiskLevel.HIGH,
                "review-policy", "Transaction requires analyst review");
    }
}

@Component
class ApproveDecisionPolicy extends BaseDecisionPolicy {

    @Override
    public int priority() {
        return 5;
    }

    @Override
    public boolean matches(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return true;
    }

    @Override
    public AegisDomainModels.Decision decide(AegisDomainModels.FraudScore fraudScore, AegisEnums.StressLevel stressLevel) {
        return decision(fraudScore, stressLevel, AegisEnums.DecisionStatus.APPROVE, AegisEnums.RiskLevel.LOW,
                "approve-policy", "Risk remains within the auto-approval band");
    }
}

record DecisionRequest(@NotNull AegisDomainModels.FraudScore fraudScore, @NotNull AegisEnums.StressLevel stressLevel) {
}
