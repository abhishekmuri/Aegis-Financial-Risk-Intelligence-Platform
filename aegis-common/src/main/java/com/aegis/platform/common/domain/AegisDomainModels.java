package com.aegis.platform.common.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class AegisDomainModels {

    private AegisDomainModels() {
    }

    public record Transaction(
            UUID transactionId,
            String externalReference,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            AegisValueObjects.Money amount,
            AegisEnums.TransactionType type,
            AegisEnums.TransactionStatus status,
            Instant occurredAt,
            AegisValueObjects.GeoLocation location,
            AegisValueObjects.DeviceFingerprint deviceFingerprint,
            String correlationId
    ) {
    }

    public record CustomerProfile(
            UUID customerId,
            String fullName,
            String segment,
            AegisEnums.RiskLevel riskLevel,
            BigDecimal kycScore,
            Set<String> watchlistFlags,
            Instant onboardedAt
    ) {
    }

    public record MerchantProfile(
            UUID merchantId,
            String name,
            String categoryCode,
            AegisEnums.RiskLevel riskLevel,
            AegisValueObjects.GeoLocation location,
            BigDecimal chargebackRate,
            boolean highRisk
    ) {
    }

    public record FraudScore(
            UUID transactionId,
            BigDecimal score,
            AegisEnums.RiskLevel riskLevel,
            AegisEnums.ScoringMode scoringMode,
            List<String> reasons,
            Instant scoredAt
    ) {
    }

    public record Decision(
            UUID transactionId,
            AegisEnums.DecisionStatus decisionStatus,
            AegisEnums.RiskLevel riskLevel,
            AegisEnums.StressLevel stressLevel,
            String policyName,
            String rationale,
            Instant decidedAt
    ) {
    }

    public record RiskExposure(
            UUID portfolioId,
            BigDecimal expectedLoss,
            BigDecimal valueAtRisk,
            BigDecimal liquidityStress,
            BigDecimal operationalRisk,
            AegisEnums.StressLevel stressLevel,
            Instant calculatedAt
    ) {
    }

    public record PortfolioSnapshot(
            UUID portfolioId,
            String portfolioName,
            BigDecimal grossExposure,
            BigDecimal netExposure,
            BigDecimal liquidityBuffer,
            Instant capturedAt
    ) {
    }

    public record StressScenario(
            UUID scenarioId,
            AegisEnums.ScenarioType scenarioType,
            String name,
            AegisEnums.StressLevel stressLevel,
            BigDecimal shockMagnitude,
            Instant requestedAt
    ) {
    }

    public record StressResult(
            UUID scenarioId,
            UUID portfolioId,
            BigDecimal projectedLoss,
            BigDecimal capitalImpact,
            BigDecimal liquidityImpact,
            AegisEnums.StressLevel stressLevel,
            Instant completedAt,
            String summary
        ) {
    }

    public record CustomerRiskSnapshot(
            UUID customerId,
            BigDecimal rollingFraudScore,
            BigDecimal exposureScore,
            AegisEnums.RiskLevel riskLevel,
            Instant updatedAt
    ) {
    }

    public record AccountRiskSnapshot(
            UUID accountId,
            BigDecimal rollingFraudScore,
            BigDecimal exposureScore,
            AegisEnums.RiskLevel riskLevel,
            Instant updatedAt
    ) {
    }

    public record MerchantRiskSnapshot(
            UUID merchantId,
            BigDecimal rollingFraudScore,
            BigDecimal exposureScore,
            AegisEnums.RiskLevel riskLevel,
            Instant updatedAt
    ) {
    }

    public record StressRecommendation(
            UUID scenarioId,
            UUID portfolioId,
            AegisEnums.DecisionStatus recommendedAction,
            String rationale,
            Instant createdAt
    ) {
    }

    public record Alert(
            UUID alertId,
            UUID entityId,
            String entityType,
            AegisEnums.AlertSeverity severity,
            String message,
            Instant createdAt,
            boolean acknowledged
    ) {
    }

    public record CaseRecord(
            UUID caseId,
            UUID alertId,
            AegisEnums.CaseStatus status,
            String assignedTo,
            String notes,
            Instant openedAt
    ) {
    }
}
