package com.aegis.platform.stress;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.InMemoryIdempotencyStore;
import com.aegis.platform.common.messaging.KafkaTopics;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StressTestingServiceTest {

    @Test
    void marketDataCalibratesScenarioOutputs() {
        DefaultStressTestingService service = new DefaultStressTestingService(
                new InMemoryIdempotencyStore(),
                new ScenarioRunnerFactory(List.of(
                        new MarketShockScenarioRunner(),
                        new LiquidityShockScenarioRunner(),
                        new CounterpartyFailureScenarioRunner(),
                        new RegulatoryShockScenarioRunner(),
                        new FraudWaveScenarioRunner()
                )),
                new DeterministicRecommendationAdapter(),
                new NoOpKafkaEventPublisher()
        );

        AegisDomainModels.PortfolioSnapshot snapshot = snapshot();
        AegisDomainModels.StressScenario scenario = scenario(snapshot.portfolioId());
        AegisDomainModels.StressResult baseline = service.runScenario(scenario, snapshot);

        service.onMarketData(new ConsumerRecord<>(KafkaTopics.MARKET_NORMALIZED, 0, 0L, snapshot.portfolioId().toString(),
                new AegisEventContracts.MarketNormalizedEvent(
                        new AegisEventContracts.EventMetadata("corr-2", "idem-2", Instant.now(), "test"),
                        snapshot.portfolioId(),
                        Map.of("spx", BigDecimal.valueOf(-0.30), "rates", BigDecimal.valueOf(0.20))
                )));

        AegisDomainModels.StressResult calibrated = service.runScenario(scenario, snapshot);

        assertTrue(calibrated.projectedLoss().compareTo(baseline.projectedLoss()) > 0);
        assertEquals(AegisEnums.StressLevel.SEVERE, calibrated.stressLevel());
    }

    @Test
    void portfolioSnapshotTriggersAutomatedStressRunUsingMacroCalibration() {
        RecordingKafkaEventPublisher publisher = new RecordingKafkaEventPublisher();
        DefaultStressTestingService service = new DefaultStressTestingService(
                new InMemoryIdempotencyStore(),
                new ScenarioRunnerFactory(List.of(
                        new MarketShockScenarioRunner(),
                        new LiquidityShockScenarioRunner(),
                        new CounterpartyFailureScenarioRunner(),
                        new RegulatoryShockScenarioRunner(),
                        new FraudWaveScenarioRunner()
                )),
                new DeterministicRecommendationAdapter(),
                publisher
        );

        AegisDomainModels.PortfolioSnapshot snapshot = snapshot();
        service.onMacroIndicator(new ConsumerRecord<>(KafkaTopics.MACRO_INDICATORS, 0, 0L, "inflation",
                new AegisEventContracts.MacroIndicatorEvent(
                        new AegisEventContracts.EventMetadata("corr-3", "idem-3", Instant.now(), "test"),
                        "inflation",
                        BigDecimal.valueOf(8.20),
                        Instant.now()
                )));

        service.onPortfolioSnapshot(new ConsumerRecord<>(KafkaTopics.RISK_PORTFOLIO_SNAPSHOT, 0, 0L, snapshot.portfolioId().toString(),
                new AegisEventContracts.PortfolioRiskSnapshotEvent(
                        new AegisEventContracts.EventMetadata("corr-4", "idem-4", Instant.now(), "test"),
                        snapshot
                )));

        assertFalse(publisher.publishedEvents(KafkaTopics.STRESS_SCENARIO_RESULT).isEmpty());
        AegisEventContracts.StressScenarioResultEvent resultEvent =
                (AegisEventContracts.StressScenarioResultEvent) publisher.publishedEvents(KafkaTopics.STRESS_SCENARIO_RESULT).getFirst();
        assertTrue(resultEvent.stressResult().projectedLoss().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(resultEvent.stressResult().stressLevel().compareTo(AegisEnums.StressLevel.ELEVATED) >= 0);
        assertFalse(publisher.publishedEvents(KafkaTopics.STRESS_RECOMMENDATION).isEmpty());
    }

    private AegisDomainModels.PortfolioSnapshot snapshot() {
        return new AegisDomainModels.PortfolioSnapshot(
                UUID.randomUUID(),
                "Core Portfolio",
                BigDecimal.valueOf(2_000_000),
                BigDecimal.valueOf(1_200_000),
                BigDecimal.valueOf(300_000),
                Instant.now()
        );
    }

    private AegisDomainModels.StressScenario scenario(UUID portfolioId) {
        return new AegisDomainModels.StressScenario(
                UUID.nameUUIDFromBytes(portfolioId.toString().getBytes()),
                AegisEnums.ScenarioType.MARKET_SHOCK,
                "Market shock",
                AegisEnums.StressLevel.BASELINE,
                BigDecimal.valueOf(0.20),
                Instant.now()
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

    private static final class RecordingKafkaEventPublisher extends KafkaEventPublisher {
        private final Map<String, List<Object>> publishedEvents = new java.util.concurrent.ConcurrentHashMap<>();

        private RecordingKafkaEventPublisher() {
            super(null);
        }

        @Override
        public void publish(String topic, String key, Object payload, com.aegis.platform.common.messaging.AegisEventContracts.EventMetadata metadata) {
            publishedEvents.computeIfAbsent(topic, ignored -> new ArrayList<>()).add(payload);
        }

        private List<Object> publishedEvents(String topic) {
            return publishedEvents.getOrDefault(topic, List.of());
        }
    }
}
