package com.aegis.platform.common.domain;

public final class AegisEnums {

    private AegisEnums() {
    }

    public enum TransactionType {
        PURCHASE,
        TRANSFER,
        CASH_ADVANCE,
        REFUND
    }

    public enum TransactionStatus {
        RECEIVED,
        NORMALIZED,
        SCORED,
        APPROVED,
        REVIEW,
        DECLINED
    }

    public enum RiskLevel {
        LOW,
        MEDIUM,
        HIGH,
        CRITICAL
    }

    public enum DecisionStatus {
        APPROVE,
        REVIEW,
        DECLINE,
        HOLD,
        ESCALATE
    }

    public enum StressLevel {
        BASELINE,
        ELEVATED,
        SEVERE
    }

    public enum AlertSeverity {
        INFO,
        WARNING,
        HIGH,
        CRITICAL
    }

    public enum CaseStatus {
        OPEN,
        IN_PROGRESS,
        ESCALATED,
        CLOSED
    }

    public enum ScenarioType {
        MARKET_SHOCK,
        LIQUIDITY_SHOCK,
        COUNTERPARTY_FAILURE,
        REGULATORY_SHOCK,
        FRAUD_WAVE,
        PORTFOLIO_DRAWDOWN
    }

    public enum ScoringMode {
        RULE_BASED,
        ANOMALY,
        ML,
        ENSEMBLE,
        DEFAULT
    }
}
