package com.aegis.platform.common.messaging;

public final class KafkaTopics {

    public static final String TXN_RAW = "txn.raw";
    public static final String TXN_NORMALIZED = "txn.normalized";
    public static final String TXN_ENRICHED = "txn.enriched";
    public static final String FRAUD_FEATURES = "fraud.features";
    public static final String FRAUD_SCORE_REQUEST = "fraud.score.request";
    public static final String FRAUD_SCORE_RESULT = "fraud.score.result";
    public static final String FRAUD_DECISION = "fraud.decision";
    public static final String FRAUD_ALERTS = "fraud.alerts";
    public static final String DEVICE_EVENTS = "device.events";
    public static final String MERCHANT_EVENTS = "merchant.events";
    public static final String CUSTOMER_EVENTS = "customer.events";
    public static final String WATCHLIST_EVENTS = "watchlist.events";
    public static final String RISK_EXPOSURE_UPDATE = "risk.exposure.update";
    public static final String RISK_CUSTOMER_SNAPSHOT = "risk.customer.snapshot";
    public static final String RISK_ACCOUNT_SNAPSHOT = "risk.account.snapshot";
    public static final String RISK_MERCHANT_SNAPSHOT = "risk.merchant.snapshot";
    public static final String RISK_PORTFOLIO_SNAPSHOT = "risk.portfolio.snapshot";
    public static final String MARKET_RAW = "market.raw";
    public static final String MARKET_NORMALIZED = "market.normalized";
    public static final String MACRO_INDICATORS = "macro.indicators";
    public static final String STRESS_SCENARIO_REQUEST = "stress.scenario.request";
    public static final String STRESS_SCENARIO_RESULT = "stress.scenario.result";
    public static final String STRESS_RECOMMENDATION = "stress.recommendation";
    public static final String CASE_EVENTS = "case.events";
    public static final String MODEL_DRIFT_EVENTS = "model.drift.events";
    public static final String MODEL_ROLLOUT_EVENTS = "model.rollout.events";
    public static final String AUDIT_EVENTS = "audit.events";
    public static final String DEADLETTER_PREFIX = "deadletter.";
    public static final String ALERTS = FRAUD_ALERTS;

    private KafkaTopics() {
    }

    public static String deadLetterTopic(String topicName) {
        return DEADLETTER_PREFIX + topicName;
    }
}
