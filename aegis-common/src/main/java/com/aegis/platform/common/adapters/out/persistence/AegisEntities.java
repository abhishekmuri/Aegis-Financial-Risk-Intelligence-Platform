package com.aegis.platform.common.adapters.out.persistence;

import com.aegis.platform.common.crypto.EncryptedStringAttributeConverter;
import com.aegis.platform.common.domain.AegisEnums;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class AegisEntities {

    private AegisEntities() {
    }

    @MappedSuperclass
    abstract static class BaseEntity {
        @Id
        @Column(nullable = false, updatable = false)
        UUID id;
    }

    @Entity
    @Table(name = "transactions")
    public static class TransactionEntity extends BaseEntity {
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String externalReference;
        UUID customerId;
        UUID accountId;
        UUID merchantId;
        BigDecimal amount;
        String currency;
        @Enumerated(EnumType.STRING)
        AegisEnums.TransactionType type;
        @Enumerated(EnumType.STRING)
        AegisEnums.TransactionStatus status;
        Instant occurredAt;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String country;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String region;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String city;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String deviceId;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String ipAddress;
        String channel;
        String correlationId;

        protected TransactionEntity() {
        }
    }

    @Entity
    @Table(name = "customer_profiles")
    public static class CustomerProfileEntity extends BaseEntity {
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String fullName;
        String segment;
        @Enumerated(EnumType.STRING)
        AegisEnums.RiskLevel riskLevel;
        BigDecimal kycScore;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String watchlistFlags;
        Instant onboardedAt;

        protected CustomerProfileEntity() {
        }
    }

    @Entity
    @Table(name = "merchant_profiles")
    public static class MerchantProfileEntity extends BaseEntity {
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String name;
        String categoryCode;
        @Enumerated(EnumType.STRING)
        AegisEnums.RiskLevel riskLevel;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String country;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String region;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String city;
        BigDecimal chargebackRate;
        boolean highRisk;

        protected MerchantProfileEntity() {
        }
    }

    @Entity
    @Table(name = "fraud_scores")
    public static class FraudScoreEntity extends BaseEntity {
        UUID transactionId;
        BigDecimal score;
        @Enumerated(EnumType.STRING)
        AegisEnums.RiskLevel riskLevel;
        @Enumerated(EnumType.STRING)
        AegisEnums.ScoringMode scoringMode;
        String reasons;
        Instant scoredAt;

        protected FraudScoreEntity() {
        }
    }

    @Entity
    @Table(name = "decisions")
    public static class DecisionEntity extends BaseEntity {
        UUID transactionId;
        @Enumerated(EnumType.STRING)
        AegisEnums.DecisionStatus decisionStatus;
        @Enumerated(EnumType.STRING)
        AegisEnums.RiskLevel riskLevel;
        @Enumerated(EnumType.STRING)
        AegisEnums.StressLevel stressLevel;
        String policyName;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String rationale;
        Instant decidedAt;

        protected DecisionEntity() {
        }
    }

    @Entity
    @Table(name = "risk_exposures")
    public static class RiskExposureEntity extends BaseEntity {
        UUID portfolioId;
        BigDecimal expectedLoss;
        BigDecimal valueAtRisk;
        BigDecimal liquidityStress;
        BigDecimal operationalRisk;
        @Enumerated(EnumType.STRING)
        AegisEnums.StressLevel stressLevel;
        Instant calculatedAt;

        protected RiskExposureEntity() {
        }
    }

    @Entity
    @Table(name = "portfolio_snapshots")
    public static class PortfolioSnapshotEntity extends BaseEntity {
        UUID portfolioId;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String portfolioName;
        BigDecimal grossExposure;
        BigDecimal netExposure;
        BigDecimal liquidityBuffer;
        Instant capturedAt;

        protected PortfolioSnapshotEntity() {
        }
    }

    @Entity
    @Table(name = "stress_scenarios")
    public static class StressScenarioEntity extends BaseEntity {
        @Enumerated(EnumType.STRING)
        AegisEnums.ScenarioType scenarioType;
        String name;
        @Enumerated(EnumType.STRING)
        AegisEnums.StressLevel stressLevel;
        BigDecimal shockMagnitude;
        Instant requestedAt;

        protected StressScenarioEntity() {
        }
    }

    @Entity
    @Table(name = "stress_results")
    public static class StressResultEntity extends BaseEntity {
        UUID scenarioId;
        UUID portfolioId;
        BigDecimal projectedLoss;
        BigDecimal capitalImpact;
        BigDecimal liquidityImpact;
        @Enumerated(EnumType.STRING)
        AegisEnums.StressLevel stressLevel;
        Instant completedAt;
        String summary;

        protected StressResultEntity() {
        }
    }

    @Entity
    @Table(name = "alerts")
    public static class AlertEntity extends BaseEntity {
        UUID entityId;
        String entityType;
        @Enumerated(EnumType.STRING)
        AegisEnums.AlertSeverity severity;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String message;
        Instant createdAt;
        boolean acknowledged;

        protected AlertEntity() {
        }
    }

    @Entity
    @Table(name = "case_records")
    public static class CaseRecordEntity extends BaseEntity {
        UUID alertId;
        @Enumerated(EnumType.STRING)
        AegisEnums.CaseStatus status;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String assignedTo;
        @Convert(converter = EncryptedStringAttributeConverter.class)
        String notes;
        Instant openedAt;

        protected CaseRecordEntity() {
        }
    }
}
