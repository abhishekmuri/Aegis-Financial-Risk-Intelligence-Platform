package com.aegis.platform.fraud;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.domain.AegisValueObjects;
import com.aegis.platform.common.messaging.InMemoryIdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FraudScoringServiceTest {

    @Test
    void defaultsToEnsembleScoringAndAggregatesSignals() {
        RuleBasedFraudScoringStrategy rule = new RuleBasedFraudScoringStrategy();
        AnomalyFraudScoringStrategy anomaly = new AnomalyFraudScoringStrategy();
        MlFraudScoringStrategy ml = new MlFraudScoringStrategy();
        EnsembleFraudScoringStrategy ensemble = new EnsembleFraudScoringStrategy(List.of(rule, anomaly, ml));
        DefaultFraudScoringService service = new DefaultFraudScoringService(
                new InMemoryIdempotencyStore(),
                List.of(ensemble, rule, anomaly, ml),
                new NoOpKafkaEventPublisher()
        );

        AegisDomainModels.FraudScore score = service.score(command(AegisEnums.ScoringMode.DEFAULT));

        assertEquals(AegisEnums.ScoringMode.ENSEMBLE, score.scoringMode());
        assertTrue(score.score().compareTo(BigDecimal.valueOf(0.55)) > 0);
        assertTrue(score.reasons().stream().anyMatch(reason -> reason.contains("amount-threshold-breach")));
        assertTrue(score.reasons().stream().anyMatch(reason -> reason.contains("ml-probability")));
    }

    @Test
    void ruleBasedStrategyFlagsHighRiskInputs() {
        RuleBasedFraudScoringStrategy strategy = new RuleBasedFraudScoringStrategy();

        AegisDomainModels.FraudScore score = strategy.score(command(AegisEnums.ScoringMode.RULE_BASED));

        assertEquals(AegisEnums.ScoringMode.RULE_BASED, score.scoringMode());
        assertTrue(score.score().compareTo(BigDecimal.valueOf(0.80)) >= 0);
        assertEquals(AegisEnums.RiskLevel.CRITICAL, score.riskLevel());
    }

    private FraudScoringCommand command(AegisEnums.ScoringMode scoringMode) {
        UUID customerId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID merchantId = UUID.randomUUID();
        return new FraudScoringCommand(
                new AegisDomainModels.Transaction(
                        UUID.randomUUID(),
                        "ext-123",
                        customerId,
                        accountId,
                        merchantId,
                        new AegisValueObjects.Money(BigDecimal.valueOf(9000), "USD"),
                        AegisEnums.TransactionType.PURCHASE,
                        AegisEnums.TransactionStatus.NORMALIZED,
                        Instant.now(),
                        new AegisValueObjects.GeoLocation("US", "NY", "New York"),
                        new AegisValueObjects.DeviceFingerprint("device-1", "127.0.0.1", "mobile"),
                        "corr-1"
                ),
                new AegisDomainModels.CustomerProfile(
                        customerId,
                        "Jane Doe",
                        "PREMIUM",
                        AegisEnums.RiskLevel.MEDIUM,
                        BigDecimal.valueOf(0.91),
                        Set.of("pep"),
                        Instant.now().minusSeconds(86_400)
                ),
                new AegisDomainModels.MerchantProfile(
                        merchantId,
                        "Risky Shop",
                        "7995",
                        AegisEnums.RiskLevel.HIGH,
                        new AegisValueObjects.GeoLocation("US", "NV", "Las Vegas"),
                        BigDecimal.valueOf(0.12),
                        true
                ),
                Map.of(
                        "amount_zscore", 0.95d,
                        "high_risk_channel", 0.90d,
                        "geo_velocity", 0.80d,
                        "account_velocity", 0.75d,
                        "merchant_heat", 0.70d
                ),
                scoringMode
        );
    }

    private static final class NoOpKafkaEventPublisher extends KafkaEventPublisher {
        private NoOpKafkaEventPublisher() {
            super(null);
        }

        @Override
        public void publish(String topic, String key, Object payload, com.aegis.platform.common.messaging.AegisEventContracts.EventMetadata metadata) {
        }
    }
}
