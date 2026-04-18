package com.aegis.platform.casework;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.InMemoryIdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AegisPlatformEndToEndTest {

    @Test
    void routesHighRiskTransactionFromIngestionToCaseManagement() throws Exception {
        EventBusPublisher publisher = new EventBusPublisher();

        Object entityStore = newInstance("com.aegis.platform.feature.EntityStore");
        Object featureService = newInstance(
                "com.aegis.platform.feature.DefaultFeatureEngineeringService",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        KafkaEventPublisher.class,
                        type("com.aegis.platform.feature.EntityStore")
                },
                new InMemoryIdempotencyStore(),
                publisher,
                entityStore
        );

        Object ruleStrategy = newInstance("com.aegis.platform.fraud.RuleBasedFraudScoringStrategy");
        Object anomalyStrategy = newInstance("com.aegis.platform.fraud.AnomalyFraudScoringStrategy");
        Object mlStrategy = newInstance("com.aegis.platform.fraud.MlFraudScoringStrategy");
        Object ensembleStrategy = newInstance(
                "com.aegis.platform.fraud.EnsembleFraudScoringStrategy",
                new Class<?>[]{List.class},
                List.of(ruleStrategy, anomalyStrategy, mlStrategy)
        );
        Object fraudService = newInstance(
                "com.aegis.platform.fraud.DefaultFraudScoringService",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        List.class,
                        KafkaEventPublisher.class
                },
                new InMemoryIdempotencyStore(),
                List.of(ensembleStrategy, ruleStrategy, anomalyStrategy, mlStrategy),
                publisher
        );

        Object decisionService = newInstance(
                "com.aegis.platform.decision.DefaultDecisionEngine",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        List.class,
                        KafkaEventPublisher.class
                },
                new InMemoryIdempotencyStore(),
                List.of(
                        newInstance("com.aegis.platform.decision.EscalateDecisionPolicy"),
                        newInstance("com.aegis.platform.decision.DeclineDecisionPolicy"),
                        newInstance("com.aegis.platform.decision.HoldDecisionPolicy"),
                        newInstance("com.aegis.platform.decision.ReviewDecisionPolicy"),
                        newInstance("com.aegis.platform.decision.ApproveDecisionPolicy")
                ),
                publisher
        );

        Object riskService = newInstance(
                "com.aegis.platform.risk.DefaultRiskAggregationService",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        KafkaEventPublisher.class
                },
                new InMemoryIdempotencyStore(),
                publisher
        );

        Object scenarioRunnerFactory = newInstance(
                "com.aegis.platform.stress.ScenarioRunnerFactory",
                new Class<?>[]{List.class},
                List.of(
                        newInstance("com.aegis.platform.stress.MarketShockScenarioRunner"),
                        newInstance("com.aegis.platform.stress.LiquidityShockScenarioRunner"),
                        newInstance("com.aegis.platform.stress.CounterpartyFailureScenarioRunner"),
                        newInstance("com.aegis.platform.stress.RegulatoryShockScenarioRunner"),
                        newInstance("com.aegis.platform.stress.FraudWaveScenarioRunner")
                )
        );
        Object stressService = newInstance(
                "com.aegis.platform.stress.DefaultStressTestingService",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        type("com.aegis.platform.stress.ScenarioRunnerFactory"),
                        type("com.aegis.platform.stress.ReinforcementLearningPolicyAdapter"),
                        KafkaEventPublisher.class
                },
                new InMemoryIdempotencyStore(),
                scenarioRunnerFactory,
                newInstance("com.aegis.platform.stress.DeterministicRecommendationAdapter"),
                publisher
        );

        Object alertService = newInstance(
                "com.aegis.platform.alert.DefaultAlertService",
                new Class<?>[]{
                        com.aegis.platform.common.messaging.IdempotencyStore.class,
                        KafkaEventPublisher.class
                },
                new InMemoryIdempotencyStore(),
                publisher
        );

        DefaultCaseManagementService caseService = new DefaultCaseManagementService(new InMemoryIdempotencyStore(), publisher);
        Object ingestionService = newInstance(
                "com.aegis.platform.ingestion.DefaultIngestionService",
                new Class<?>[]{KafkaEventPublisher.class},
                publisher
        );

        publisher.register(KafkaTopics.TXN_NORMALIZED, featureService, "onNormalizedTransaction");
        publisher.register(KafkaTopics.FRAUD_SCORE_REQUEST, fraudService, "onScoreRequest");
        publisher.register(KafkaTopics.FRAUD_SCORE_RESULT, decisionService, "onFraudScore");
        publisher.register(KafkaTopics.FRAUD_SCORE_RESULT, riskService, "onFraudScore");
        publisher.register(KafkaTopics.FRAUD_DECISION, riskService, "onDecision");
        publisher.register(KafkaTopics.FRAUD_DECISION, alertService, "onDecision");
        publisher.register(KafkaTopics.RISK_PORTFOLIO_SNAPSHOT, stressService, "onPortfolioSnapshot");
        publisher.register(KafkaTopics.STRESS_SCENARIO_RESULT, decisionService, "onStressScenarioResult");
        publisher.register(KafkaTopics.STRESS_SCENARIO_RESULT, alertService, "onStressResult");
        publisher.register(KafkaTopics.FRAUD_ALERTS, caseService, "onAlert");

        UUID customerId = UUID.randomUUID();
        UUID accountId = hotId(240);
        UUID merchantId = hotId(240);
        UUID transactionId = UUID.randomUUID();
        UUID portfolioId = UUID.nameUUIDFromBytes(accountId.toString().getBytes(StandardCharsets.UTF_8));
        AegisEventContracts.EventMetadata metadata =
                new AegisEventContracts.EventMetadata("corr-e2e", "idem-e2e", Instant.now(), "test");

        invokeListener(featureService, "onCustomerEvent", KafkaTopics.CUSTOMER_EVENTS, customerId.toString(),
                new AegisEventContracts.CustomerEvent(metadata, customerId, "Jane Analyst", AegisEnums.RiskLevel.HIGH));
        invokeListener(featureService, "onMerchantEvent", KafkaTopics.MERCHANT_EVENTS, merchantId.toString(),
                new AegisEventContracts.MerchantEvent(metadata, merchantId, "Risky Books", AegisEnums.RiskLevel.HIGH));
        invokeListener(featureService, "onWatchlistEvent", KafkaTopics.WATCHLIST_EVENTS, customerId.toString(),
                new AegisEventContracts.WatchlistEvent(metadata, customerId, "PEP", true));
        invokeListener(featureService, "onDeviceEvent", KafkaTopics.DEVICE_EVENTS, customerId.toString(),
                new AegisEventContracts.DeviceEvent(metadata, "device-risky", customerId, "CARD_NOT_PRESENT", "203.0.113.10"));

        invokeListener(stressService, "onMarketData", KafkaTopics.MARKET_NORMALIZED, portfolioId.toString(),
                new AegisEventContracts.MarketNormalizedEvent(
                        metadata,
                        portfolioId,
                        Map.of("spx", BigDecimal.valueOf(-0.32), "rates", BigDecimal.valueOf(0.23))
                ));
        invokeListener(stressService, "onMacroIndicator", KafkaTopics.MACRO_INDICATORS, "inflation",
                new AegisEventContracts.MacroIndicatorEvent(metadata, "inflation", BigDecimal.valueOf(8.10), Instant.now()));
        invokeListener(stressService, "onPortfolioSnapshot", KafkaTopics.RISK_PORTFOLIO_SNAPSHOT, portfolioId.toString(),
                new AegisEventContracts.PortfolioRiskSnapshotEvent(
                        metadata,
                        new AegisDomainModels.PortfolioSnapshot(
                                portfolioId,
                                "Prime Portfolio",
                                BigDecimal.valueOf(1_250_000),
                                BigDecimal.valueOf(1_050_000),
                                BigDecimal.valueOf(85_000),
                                Instant.now()
                        )
                ));

        Object rawTransactionRequest = newInstance(
                "com.aegis.platform.ingestion.RawTransactionRequest",
                new Class<?>[]{
                        UUID.class,
                        String.class,
                        UUID.class,
                        UUID.class,
                        UUID.class,
                        BigDecimal.class,
                        String.class,
                        AegisEnums.TransactionType.class,
                        String.class,
                        String.class,
                        String.class,
                        String.class,
                        String.class,
                        String.class,
                        Instant.class
                },
                transactionId,
                "txn-ext-001",
                customerId,
                accountId,
                merchantId,
                BigDecimal.valueOf(15_000),
                "USD",
                AegisEnums.TransactionType.PURCHASE,
                "CARD_NOT_PRESENT",
                "CA",
                "ON",
                "Toronto",
                "device-risky",
                "203.0.113.10",
                Instant.now()
        );
        invoke(ingestionService, "ingest", new Class<?>[]{type("com.aegis.platform.ingestion.RawTransactionRequest")}, rawTransactionRequest);

        assertFalse(publisher.events(KafkaTopics.FRAUD_SCORE_RESULT).isEmpty());
        assertFalse(publisher.events(KafkaTopics.FRAUD_DECISION).isEmpty());
        assertFalse(publisher.events(KafkaTopics.RISK_PORTFOLIO_SNAPSHOT).isEmpty());
        assertFalse(publisher.events(KafkaTopics.STRESS_SCENARIO_RESULT).isEmpty());
        assertFalse(publisher.events(KafkaTopics.FRAUD_ALERTS).isEmpty());
        assertFalse(publisher.events(KafkaTopics.CASE_EVENTS).isEmpty());

        AegisEventContracts.FraudDecisionEvent decisionEvent = publisher.lastEvent(KafkaTopics.FRAUD_DECISION, AegisEventContracts.FraudDecisionEvent.class);
        assertEquals(AegisEnums.StressLevel.SEVERE, decisionEvent.decision().stressLevel());
        assertTrue(Set.of(
                AegisEnums.DecisionStatus.ESCALATE,
                AegisEnums.DecisionStatus.DECLINE,
                AegisEnums.DecisionStatus.HOLD
        ).contains(decisionEvent.decision().decisionStatus()));

        assertTrue(publisher.events(KafkaTopics.FRAUD_ALERTS).stream()
                .map(AegisEventContracts.AlertEvent.class::cast)
                .anyMatch(event -> "TRANSACTION".equals(event.alert().entityType())));

        AegisEventContracts.CaseEvent caseEvent = publisher.lastEvent(KafkaTopics.CASE_EVENTS, AegisEventContracts.CaseEvent.class);
        AegisDomainModels.CaseRecord openedCase = caseService.getCase(caseEvent.caseRecord().caseId());
        assertEquals(AegisEnums.CaseStatus.OPEN, openedCase.status());
        assertEquals("queue:fraud-ops", openedCase.assignedTo());
    }

    private static Object newInstance(String className) throws Exception {
        Constructor<?> constructor = type(className).getDeclaredConstructor();
        constructor.setAccessible(true);
        return constructor.newInstance();
    }

    private static Object newInstance(String className, Class<?>[] parameterTypes, Object... args) throws Exception {
        Constructor<?> constructor = type(className).getDeclaredConstructor(parameterTypes);
        constructor.setAccessible(true);
        return constructor.newInstance(args);
    }

    private static Class<?> type(String className) throws Exception {
        return Class.forName(className);
    }

    private static Object invoke(Object target, String methodName, Class<?>[] parameterTypes, Object... args) throws Exception {
        Method method = target.getClass().getDeclaredMethod(methodName, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, args);
    }

    private static void invokeListener(Object target, String methodName, String topic, String key, Object payload) throws Exception {
        Method method = target.getClass().getDeclaredMethod(methodName, ConsumerRecord.class);
        method.setAccessible(true);
        method.invoke(target, new ConsumerRecord<>(topic, 0, 0L, key, payload));
    }

    private static UUID hotId(int minimumBucket) {
        UUID candidate = UUID.randomUUID();
        while ((candidate.hashCode() & 255) < minimumBucket) {
            candidate = UUID.randomUUID();
        }
        return candidate;
    }

    private static final class EventBusPublisher extends KafkaEventPublisher {
        private final Map<String, List<MethodHandler>> handlers = new ConcurrentHashMap<>();
        private final Map<String, List<Object>> eventsByTopic = new ConcurrentHashMap<>();
        private final Map<String, Long> offsets = new ConcurrentHashMap<>();

        private EventBusPublisher() {
            super(null);
        }

        @Override
        public void publish(String topic, String key, Object payload, AegisEventContracts.EventMetadata metadata) {
            eventsByTopic.computeIfAbsent(topic, ignored -> new CopyOnWriteArrayList<>()).add(payload);
            long offset = offsets.merge(topic, 1L, Long::sum) - 1L;
            ConsumerRecord<String, Object> record = new ConsumerRecord<>(topic, 0, offset, key, payload);
            for (MethodHandler handler : handlers.getOrDefault(topic, List.of())) {
                handler.invoke(record);
            }
        }

        private void register(String topic, Object target, String methodName) throws Exception {
            Method method = target.getClass().getDeclaredMethod(methodName, ConsumerRecord.class);
            method.setAccessible(true);
            handlers.computeIfAbsent(topic, ignored -> new CopyOnWriteArrayList<>()).add(new MethodHandler(target, method));
        }

        private List<Object> events(String topic) {
            return eventsByTopic.getOrDefault(topic, List.of());
        }

        private <T> T lastEvent(String topic, Class<T> eventType) {
            List<Object> events = events(topic);
            return eventType.cast(events.get(events.size() - 1));
        }
    }

    private record MethodHandler(Object target, Method method) {
        private void invoke(ConsumerRecord<String, Object> record) {
            try {
                method.invoke(target, record);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Unable to route test event to " + method.getName(), ex);
            }
        }
    }
}
