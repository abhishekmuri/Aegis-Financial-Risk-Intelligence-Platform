package com.aegis.platform.risk;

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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
public class RiskServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RiskServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/risk")
class RiskController {

    private final RiskAggregationUseCase riskAggregationUseCase;

    RiskController(RiskAggregationUseCase riskAggregationUseCase) {
        this.riskAggregationUseCase = riskAggregationUseCase;
    }

    @PostMapping("/exposures")
    AegisDomainModels.RiskExposure calculate(@Valid @RequestBody RiskExposureRequest request) {
        return riskAggregationUseCase.calculateExposure(request.portfolioSnapshot(), request.stressLevel());
    }

    @GetMapping("/exposures/{portfolioId}")
    AegisDomainModels.RiskExposure find(@PathVariable UUID portfolioId) {
        return riskAggregationUseCase.findExposure(portfolioId);
    }

    @GetMapping("/customer/{customerId}")
    AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(@PathVariable UUID customerId) {
        return riskAggregationUseCase.getCustomerRisk(customerId);
    }

    @GetMapping("/account/{accountId}")
    AegisDomainModels.AccountRiskSnapshot getAccountRisk(@PathVariable UUID accountId) {
        return riskAggregationUseCase.getAccountRisk(accountId);
    }

    @GetMapping("/merchant/{merchantId}")
    AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(@PathVariable UUID merchantId) {
        return riskAggregationUseCase.getMerchantRisk(merchantId);
    }
}

interface RiskAggregationUseCase {
    AegisDomainModels.RiskExposure calculateExposure(AegisDomainModels.PortfolioSnapshot snapshot, AegisEnums.StressLevel stressLevel);

    AegisDomainModels.RiskExposure findExposure(UUID portfolioId);

    AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(UUID customerId);

    AegisDomainModels.AccountRiskSnapshot getAccountRisk(UUID accountId);

    AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(UUID merchantId);
}

@Service
class DefaultRiskAggregationService extends ReliableKafkaConsumerSupport<AegisEventContracts.FraudScoreResultEvent>
        implements RiskAggregationUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultRiskAggregationService.class);

    private final KafkaEventPublisher eventPublisher;
    private final IdempotencyStore idempotencyStore;
    private final Map<UUID, AegisDomainModels.CustomerRiskSnapshot> customerSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.AccountRiskSnapshot> accountSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.MerchantRiskSnapshot> merchantSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.PortfolioSnapshot> portfolioSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.RiskExposure> exposures = new ConcurrentHashMap<>();

    DefaultRiskAggregationService(IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher) {
        super(idempotencyStore);
        this.idempotencyStore = idempotencyStore;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public AegisDomainModels.RiskExposure calculateExposure(AegisDomainModels.PortfolioSnapshot snapshot, AegisEnums.StressLevel stressLevel) {
        BigDecimal expectedLoss = snapshot.netExposure().multiply(multiplier(stressLevel));
        BigDecimal valueAtRisk = snapshot.grossExposure().multiply(multiplier(stressLevel).add(BigDecimal.valueOf(0.08)));
        BigDecimal liquidityStress = snapshot.liquidityBuffer().multiply(multiplier(stressLevel));
        BigDecimal operationalRisk = expectedLoss.multiply(BigDecimal.valueOf(0.35));
        AegisDomainModels.RiskExposure exposure = new AegisDomainModels.RiskExposure(
                snapshot.portfolioId(),
                expectedLoss.setScale(2, RoundingMode.HALF_UP),
                valueAtRisk.setScale(2, RoundingMode.HALF_UP),
                liquidityStress.setScale(2, RoundingMode.HALF_UP),
                operationalRisk.setScale(2, RoundingMode.HALF_UP),
                stressLevel,
                Instant.now()
        );
        exposures.put(snapshot.portfolioId(), exposure);
        return exposure;
    }

    @Override
    public AegisDomainModels.RiskExposure findExposure(UUID portfolioId) {
        return exposures.getOrDefault(portfolioId, new AegisDomainModels.RiskExposure(
                portfolioId,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                AegisEnums.StressLevel.BASELINE,
                Instant.now()
        ));
    }

    @Override
    public AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(UUID customerId) {
        return customerSnapshots.getOrDefault(customerId,
                new AegisDomainModels.CustomerRiskSnapshot(customerId, BigDecimal.ZERO, BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public AegisDomainModels.AccountRiskSnapshot getAccountRisk(UUID accountId) {
        return accountSnapshots.getOrDefault(accountId,
                new AegisDomainModels.AccountRiskSnapshot(accountId, BigDecimal.ZERO, BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(UUID merchantId) {
        return merchantSnapshots.getOrDefault(merchantId,
                new AegisDomainModels.MerchantRiskSnapshot(merchantId, BigDecimal.ZERO, BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_SCORE_RESULT, groupId = "aegis-risk-service-score")
    void onFraudScore(ConsumerRecord<String, AegisEventContracts.FraudScoreResultEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            AegisEventContracts.EventMetadata metadata =
                    new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-risk-service");
            AegisDomainModels.CustomerRiskSnapshot customerSnapshot = customerSnapshots.compute(payload.customerId(),
                    (id, current) -> nextCustomerSnapshot(id, current, payload.fraudScore().score()));
            AegisDomainModels.AccountRiskSnapshot accountSnapshot = accountSnapshots.compute(payload.accountId(),
                    (id, current) -> nextAccountSnapshot(id, current, payload.fraudScore().score()));
            AegisDomainModels.MerchantRiskSnapshot merchantSnapshot = merchantSnapshots.compute(payload.merchantId(),
                    (id, current) -> nextMerchantSnapshot(id, current, payload.fraudScore().score()));

            eventPublisher.publish(KafkaTopics.RISK_CUSTOMER_SNAPSHOT, payload.customerId().toString(),
                    new AegisEventContracts.CustomerRiskSnapshotEvent(metadata, customerSnapshot), metadata);
            eventPublisher.publish(KafkaTopics.RISK_ACCOUNT_SNAPSHOT, payload.accountId().toString(),
                    new AegisEventContracts.AccountRiskSnapshotEvent(metadata, accountSnapshot), metadata);
            eventPublisher.publish(KafkaTopics.RISK_MERCHANT_SNAPSHOT, payload.merchantId().toString(),
                    new AegisEventContracts.MerchantRiskSnapshotEvent(metadata, merchantSnapshot), metadata);
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_DECISION, groupId = "aegis-risk-service-decision")
    void onDecision(ConsumerRecord<String, AegisEventContracts.FraudDecisionEvent> record) {
        AegisEventContracts.FraudDecisionEvent event = record.value();
        UUID portfolioId = UUID.nameUUIDFromBytes(event.accountId().toString().getBytes());
        BigDecimal grossExposure = switch (event.decision().decisionStatus()) {
            case DECLINE, ESCALATE -> BigDecimal.valueOf(250_000);
            case HOLD -> BigDecimal.valueOf(180_000);
            case REVIEW -> BigDecimal.valueOf(140_000);
            default -> BigDecimal.valueOf(95_000);
        };
        AegisDomainModels.PortfolioSnapshot snapshot = new AegisDomainModels.PortfolioSnapshot(
                portfolioId,
                "Portfolio-" + event.accountId(),
                grossExposure,
                grossExposure.multiply(BigDecimal.valueOf(0.82)),
                BigDecimal.valueOf(45_000),
                Instant.now()
        );
        portfolioSnapshots.put(portfolioId, snapshot);

        AegisDomainModels.RiskExposure exposure = calculateExposure(snapshot, event.decision().stressLevel());
        AegisEventContracts.EventMetadata metadata = event.metadata();
        eventPublisher.publish(KafkaTopics.RISK_PORTFOLIO_SNAPSHOT, portfolioId.toString(),
                new AegisEventContracts.PortfolioRiskSnapshotEvent(metadata, snapshot), metadata);
        eventPublisher.publish(KafkaTopics.RISK_EXPOSURE_UPDATE, portfolioId.toString(),
                new AegisEventContracts.RiskExposureUpdateEvent(metadata, portfolioId, exposure), metadata);
    }

    private AegisDomainModels.CustomerRiskSnapshot nextCustomerSnapshot(UUID customerId, AegisDomainModels.CustomerRiskSnapshot current, BigDecimal score) {
        BigDecimal rolling = current == null ? score : smooth(current.rollingFraudScore(), score);
        return new AegisDomainModels.CustomerRiskSnapshot(customerId, rolling, rolling.multiply(BigDecimal.valueOf(0.9)),
                classify(rolling), Instant.now());
    }

    private AegisDomainModels.AccountRiskSnapshot nextAccountSnapshot(UUID accountId, AegisDomainModels.AccountRiskSnapshot current, BigDecimal score) {
        BigDecimal rolling = current == null ? score : smooth(current.rollingFraudScore(), score);
        return new AegisDomainModels.AccountRiskSnapshot(accountId, rolling, rolling.multiply(BigDecimal.valueOf(1.1)),
                classify(rolling), Instant.now());
    }

    private AegisDomainModels.MerchantRiskSnapshot nextMerchantSnapshot(UUID merchantId, AegisDomainModels.MerchantRiskSnapshot current, BigDecimal score) {
        BigDecimal rolling = current == null ? score : smooth(current.rollingFraudScore(), score);
        return new AegisDomainModels.MerchantRiskSnapshot(merchantId, rolling, rolling.multiply(BigDecimal.valueOf(0.8)),
                classify(rolling), Instant.now());
    }

    private BigDecimal smooth(BigDecimal current, BigDecimal next) {
        return current.multiply(BigDecimal.valueOf(0.7)).add(next.multiply(BigDecimal.valueOf(0.3))).setScale(4, RoundingMode.HALF_UP);
    }

    private AegisEnums.RiskLevel classify(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(0.80)) >= 0) {
            return AegisEnums.RiskLevel.CRITICAL;
        }
        if (score.compareTo(BigDecimal.valueOf(0.60)) >= 0) {
            return AegisEnums.RiskLevel.HIGH;
        }
        if (score.compareTo(BigDecimal.valueOf(0.35)) >= 0) {
            return AegisEnums.RiskLevel.MEDIUM;
        }
        return AegisEnums.RiskLevel.LOW;
    }

    private BigDecimal multiplier(AegisEnums.StressLevel stressLevel) {
        return switch (stressLevel) {
            case BASELINE -> BigDecimal.valueOf(0.06);
            case ELEVATED -> BigDecimal.valueOf(0.11);
            case SEVERE -> BigDecimal.valueOf(0.19);
        };
    }
}

record RiskExposureRequest(
        @NotNull AegisDomainModels.PortfolioSnapshot portfolioSnapshot,
        @NotNull AegisEnums.StressLevel stressLevel
) {
}
