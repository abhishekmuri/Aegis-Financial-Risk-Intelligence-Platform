package com.aegis.platform.common.config;

import com.aegis.platform.common.messaging.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
@ConditionalOnProperty(value = "aegis.kafka.topics.auto-create", havingValue = "true", matchIfMissing = true)
public class KafkaTopicConfiguration {

    @Bean
    NewTopic txnRawTopic() {
        return TopicBuilder.name(KafkaTopics.TXN_RAW).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic txnNormalizedTopic() {
        return TopicBuilder.name(KafkaTopics.TXN_NORMALIZED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic txnEnrichedTopic() {
        return TopicBuilder.name(KafkaTopics.TXN_ENRICHED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudFeaturesTopic() {
        return TopicBuilder.name(KafkaTopics.FRAUD_FEATURES).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudScoreRequestTopic() {
        return TopicBuilder.name(KafkaTopics.FRAUD_SCORE_REQUEST).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudScoreResultTopic() {
        return TopicBuilder.name(KafkaTopics.FRAUD_SCORE_RESULT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudDecisionTopic() {
        return TopicBuilder.name(KafkaTopics.FRAUD_DECISION).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudAlertsTopic() {
        return TopicBuilder.name(KafkaTopics.FRAUD_ALERTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic deviceEventsTopic() {
        return TopicBuilder.name(KafkaTopics.DEVICE_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic merchantEventsTopic() {
        return TopicBuilder.name(KafkaTopics.MERCHANT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic customerEventsTopic() {
        return TopicBuilder.name(KafkaTopics.CUSTOMER_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic watchlistEventsTopic() {
        return TopicBuilder.name(KafkaTopics.WATCHLIST_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic riskExposureUpdateTopic() {
        return TopicBuilder.name(KafkaTopics.RISK_EXPOSURE_UPDATE).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic riskCustomerSnapshotTopic() {
        return TopicBuilder.name(KafkaTopics.RISK_CUSTOMER_SNAPSHOT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic riskAccountSnapshotTopic() {
        return TopicBuilder.name(KafkaTopics.RISK_ACCOUNT_SNAPSHOT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic riskMerchantSnapshotTopic() {
        return TopicBuilder.name(KafkaTopics.RISK_MERCHANT_SNAPSHOT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic riskPortfolioSnapshotTopic() {
        return TopicBuilder.name(KafkaTopics.RISK_PORTFOLIO_SNAPSHOT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic marketRawTopic() {
        return TopicBuilder.name(KafkaTopics.MARKET_RAW).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic marketNormalizedTopic() {
        return TopicBuilder.name(KafkaTopics.MARKET_NORMALIZED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic macroIndicatorsTopic() {
        return TopicBuilder.name(KafkaTopics.MACRO_INDICATORS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic stressScenarioRequestTopic() {
        return TopicBuilder.name(KafkaTopics.STRESS_SCENARIO_REQUEST).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic stressScenarioResultTopic() {
        return TopicBuilder.name(KafkaTopics.STRESS_SCENARIO_RESULT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic stressRecommendationTopic() {
        return TopicBuilder.name(KafkaTopics.STRESS_RECOMMENDATION).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic caseEventsTopic() {
        return TopicBuilder.name(KafkaTopics.CASE_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic modelDriftEventsTopic() {
        return TopicBuilder.name(KafkaTopics.MODEL_DRIFT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic modelRolloutEventsTopic() {
        return TopicBuilder.name(KafkaTopics.MODEL_ROLLOUT_EVENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic auditEventsTopic() {
        return TopicBuilder.name(KafkaTopics.AUDIT_EVENTS).partitions(3).replicas(1).build();
    }

}
