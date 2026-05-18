package com.aegis.platform.fraud;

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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.aegis.platform.common.security.AegisAuthorities;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform",
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class
        }
)
public class FraudServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FraudServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/fraud")
class FraudController {

    private final FraudScoringUseCase fraudScoringUseCase;

    FraudController(FraudScoringUseCase fraudScoringUseCase) {
        this.fraudScoringUseCase = fraudScoringUseCase;
    }

    @PostMapping("/score")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.FRAUD_SCORE_EXECUTE + "')")
    AegisDomainModels.FraudScore score(@Valid @RequestBody FraudScoringCommand command) {
        return fraudScoringUseCase.score(command);
    }
}

interface FraudScoringUseCase {
    AegisDomainModels.FraudScore score(FraudScoringCommand command);
}

@Service
class DefaultFraudScoringService extends ReliableKafkaConsumerSupport<AegisEventContracts.FraudScoreRequestEvent>
        implements FraudScoringUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultFraudScoringService.class);

    private final List<FraudScoringStrategy> strategies;
    private final KafkaEventPublisher eventPublisher;

    DefaultFraudScoringService(
            IdempotencyStore idempotencyStore,
            List<FraudScoringStrategy> strategies,
            KafkaEventPublisher eventPublisher
    ) {
        super(idempotencyStore);
        this.strategies = strategies.stream().sorted(Comparator.comparing(FraudScoringStrategy::order)).toList();
        this.eventPublisher = eventPublisher;
    }

    @Override
    public AegisDomainModels.FraudScore score(FraudScoringCommand command) {
        AegisEnums.ScoringMode requestedMode =
                command.scoringMode() == null || command.scoringMode() == AegisEnums.ScoringMode.DEFAULT
                        ? AegisEnums.ScoringMode.ENSEMBLE
                        : command.scoringMode();
        return strategies.stream()
                .filter(strategy -> strategy.supports() == requestedMode)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No strategy for " + requestedMode))
                .score(command);
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_SCORE_REQUEST, groupId = "aegis-fraud-service")
    void onScoreRequest(ConsumerRecord<String, AegisEventContracts.FraudScoreRequestEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            FraudScoringCommand command = new FraudScoringCommand(
                    payload.transaction(),
                    payload.customerProfile(),
                    payload.merchantProfile(),
                    payload.features(),
                    payload.requestedMode()
            );
            AegisDomainModels.FraudScore fraudScore = score(command);
            AegisEventContracts.EventMetadata metadata =
                    new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-fraud-service");
            eventPublisher.publish(
                    KafkaTopics.FRAUD_SCORE_RESULT,
                    fraudScore.transactionId().toString(),
                    new AegisEventContracts.FraudScoreResultEvent(
                            metadata,
                            fraudScore.transactionId(),
                            payload.transaction().customerId(),
                            payload.transaction().accountId(),
                            payload.transaction().merchantId(),
                            fraudScore
                    ),
                    metadata
            );
        });
    }
}

interface FraudScoringStrategy {
    AegisEnums.ScoringMode supports();

    default int order() {
        return 100;
    }

    AegisDomainModels.FraudScore score(FraudScoringCommand command);
}

@Component
class RuleBasedFraudScoringStrategy implements FraudScoringStrategy {

    @Override
    public AegisEnums.ScoringMode supports() {
        return AegisEnums.ScoringMode.RULE_BASED;
    }

    @Override
    public int order() {
        return 1;
    }

    @Override
    public AegisDomainModels.FraudScore score(FraudScoringCommand command) {
        BigDecimal score = BigDecimal.ZERO;
        List<String> reasons = new ArrayList<>();
        if (command.transaction().amount().amount().compareTo(BigDecimal.valueOf(5_000)) > 0) {
            score = score.add(BigDecimal.valueOf(0.35));
            reasons.add("amount-threshold-breach");
        }
        if (command.merchantProfile().highRisk()) {
            score = score.add(BigDecimal.valueOf(0.25));
            reasons.add("high-risk-merchant");
        }
        if (!command.customerProfile().watchlistFlags().isEmpty()) {
            score = score.add(BigDecimal.valueOf(0.20));
            reasons.add("customer-watchlist-hit");
        }
        if (command.features().getOrDefault("high_risk_channel", 0d) > 0.5d) {
            score = score.add(BigDecimal.valueOf(0.15));
            reasons.add("device-channel-risk");
        }
        return score(command, score.min(BigDecimal.ONE), reasons);
    }

    protected AegisDomainModels.FraudScore score(FraudScoringCommand command, BigDecimal score, List<String> reasons) {
        return new AegisDomainModels.FraudScore(
                command.transaction().transactionId(),
                score,
                classify(score),
                supports(),
                reasons,
                Instant.now()
        );
    }

    protected AegisEnums.RiskLevel classify(BigDecimal score) {
        if (score.compareTo(BigDecimal.valueOf(0.85)) >= 0) {
            return AegisEnums.RiskLevel.CRITICAL;
        }
        if (score.compareTo(BigDecimal.valueOf(0.65)) >= 0) {
            return AegisEnums.RiskLevel.HIGH;
        }
        if (score.compareTo(BigDecimal.valueOf(0.35)) >= 0) {
            return AegisEnums.RiskLevel.MEDIUM;
        }
        return AegisEnums.RiskLevel.LOW;
    }
}

@Component
class AnomalyFraudScoringStrategy extends RuleBasedFraudScoringStrategy {

    @Override
    public AegisEnums.ScoringMode supports() {
        return AegisEnums.ScoringMode.ANOMALY;
    }

    @Override
    public int order() {
        return 2;
    }

    @Override
    public AegisDomainModels.FraudScore score(FraudScoringCommand command) {
        double avgSignal = command.features().values().stream().mapToDouble(Double::doubleValue).average().orElse(0.1d);
        BigDecimal score = BigDecimal.valueOf(Math.min(0.95d, avgSignal));
        return score(command, score, List.of("anomaly-distance:" + avgSignal));
    }
}

@Component
class MlFraudScoringStrategy extends RuleBasedFraudScoringStrategy {

    @Override
    public AegisEnums.ScoringMode supports() {
        return AegisEnums.ScoringMode.ML;
    }

    @Override
    public int order() {
        return 3;
    }

    @Override
    public AegisDomainModels.FraudScore score(FraudScoringCommand command) {
        double weighted = command.features().getOrDefault("amount_zscore", 0d) * 0.35d
                + command.features().getOrDefault("high_risk_channel", 0d) * 0.20d
                + command.features().getOrDefault("geo_velocity", 0d) * 0.20d
                + command.features().getOrDefault("account_velocity", 0d) * 0.15d
                + command.features().getOrDefault("merchant_heat", 0d) * 0.10d;
        BigDecimal score = BigDecimal.valueOf(Math.min(0.99d, weighted));
        return score(command, score, List.of("ml-probability:" + score));
    }
}

@Component
class EnsembleFraudScoringStrategy extends RuleBasedFraudScoringStrategy {

    private final List<FraudScoringStrategy> delegates;

    EnsembleFraudScoringStrategy(List<FraudScoringStrategy> delegates) {
        this.delegates = delegates.stream()
                .filter(strategy -> strategy.supports() != AegisEnums.ScoringMode.ENSEMBLE)
                .sorted(Comparator.comparing(FraudScoringStrategy::order))
                .toList();
    }

    @Override
    public AegisEnums.ScoringMode supports() {
        return AegisEnums.ScoringMode.ENSEMBLE;
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public AegisDomainModels.FraudScore score(FraudScoringCommand command) {
        List<AegisDomainModels.FraudScore> componentScores = delegates.stream()
                .map(strategy -> strategy.score(new FraudScoringCommand(
                        command.transaction(),
                        command.customerProfile(),
                        command.merchantProfile(),
                        command.features(),
                        strategy.supports()
                )))
                .toList();

        BigDecimal averaged = componentScores.stream()
                .map(AegisDomainModels.FraudScore::score)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(componentScores.size()), 4, RoundingMode.HALF_UP);

        List<String> reasons = componentScores.stream()
                .flatMap(score -> score.reasons().stream())
                .distinct()
                .toList();
        return score(command, averaged, reasons);
    }
}

record FraudScoringCommand(
        @NotNull AegisDomainModels.Transaction transaction,
        @NotNull AegisDomainModels.CustomerProfile customerProfile,
        @NotNull AegisDomainModels.MerchantProfile merchantProfile,
        @NotNull Map<String, Double> features,
        AegisEnums.ScoringMode scoringMode
) {
}
