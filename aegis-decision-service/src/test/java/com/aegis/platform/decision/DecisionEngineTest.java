package com.aegis.platform.decision;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.InMemoryIdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecisionEngineTest {

    @Test
    void severeStressUpdatesDecisionOutcomeToHold() {
        RecordingKafkaEventPublisher publisher = new RecordingKafkaEventPublisher();
        DefaultDecisionEngine engine = new DefaultDecisionEngine(
                new InMemoryIdempotencyStore(),
                List.of(
                        new EscalateDecisionPolicy(),
                        new DeclineDecisionPolicy(),
                        new HoldDecisionPolicy(),
                        new ReviewDecisionPolicy(),
                        new ApproveDecisionPolicy()
                ),
                publisher
        );

        UUID transactionId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        UUID portfolioId = UUID.nameUUIDFromBytes(accountId.toString().getBytes(StandardCharsets.UTF_8));
        AegisEventContracts.EventMetadata metadata =
                new AegisEventContracts.EventMetadata("corr-1", "idem-1", Instant.now(), "test");

        engine.onStressScenarioResult(new ConsumerRecord<>(KafkaTopics.STRESS_SCENARIO_RESULT, 0, 0L, portfolioId.toString(),
                new AegisEventContracts.StressScenarioResultEvent(
                        metadata,
                        new AegisDomainModels.StressResult(UUID.randomUUID(), portfolioId, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE,
                                AegisEnums.StressLevel.SEVERE, Instant.now(), "severe")
                )));

        engine.onFraudScore(new ConsumerRecord<>(KafkaTopics.FRAUD_SCORE_RESULT, 0, 0L, transactionId.toString(),
                new AegisEventContracts.FraudScoreResultEvent(
                        metadata,
                        transactionId,
                        UUID.randomUUID(),
                        accountId,
                        UUID.randomUUID(),
                        new AegisDomainModels.FraudScore(
                                transactionId,
                                BigDecimal.valueOf(0.70),
                                AegisEnums.RiskLevel.HIGH,
                                AegisEnums.ScoringMode.ENSEMBLE,
                                List.of("demo"),
                                Instant.now()
                        )
                )));

        AegisDomainModels.Decision decision = engine.getDecision(transactionId);

        assertEquals(AegisEnums.DecisionStatus.HOLD, decision.decisionStatus());
        assertEquals(AegisEnums.StressLevel.SEVERE, decision.stressLevel());
        assertTrue(publisher.publishedTopics.contains(KafkaTopics.FRAUD_DECISION));
    }

    @Test
    void returnsSafeReviewDecisionWhenCacheMissOccurs() {
        DefaultDecisionEngine engine = new DefaultDecisionEngine(
                new InMemoryIdempotencyStore(),
                List.of(
                        new EscalateDecisionPolicy(),
                        new DeclineDecisionPolicy(),
                        new HoldDecisionPolicy(),
                        new ReviewDecisionPolicy(),
                        new ApproveDecisionPolicy()
                ),
                new RecordingKafkaEventPublisher()
        );

        AegisDomainModels.Decision decision = engine.getDecision(UUID.randomUUID());

        assertEquals(AegisEnums.DecisionStatus.REVIEW, decision.decisionStatus());
        assertEquals("cache-miss-safe-review", decision.policyName());
    }

    private static final class RecordingKafkaEventPublisher extends KafkaEventPublisher {
        private final List<String> publishedTopics = new ArrayList<>();

        private RecordingKafkaEventPublisher() {
            super(null);
        }

        @Override
        public void publish(String topic, String key, Object payload, com.aegis.platform.common.messaging.AegisEventContracts.EventMetadata metadata) {
            publishedTopics.add(topic);
        }
    }
}
