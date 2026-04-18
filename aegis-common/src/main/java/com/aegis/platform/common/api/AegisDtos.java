package com.aegis.platform.common.api;

import com.aegis.platform.common.domain.AegisEnums;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AegisDtos {

    private AegisDtos() {
    }

    public record TransactionDto(
            UUID transactionId,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            BigDecimal amount,
            String currency,
            AegisEnums.TransactionType transactionType,
            Instant occurredAt
    ) {
    }

    public record FraudScoreDto(UUID transactionId, BigDecimal score, AegisEnums.RiskLevel riskLevel, List<String> reasons) {
    }

    public record DecisionDto(UUID transactionId, AegisEnums.DecisionStatus decisionStatus, String rationale) {
    }

    public record RiskExposureDto(UUID portfolioId, BigDecimal expectedLoss, BigDecimal valueAtRisk, BigDecimal operationalRisk) {
    }

    public record PortfolioSnapshotDto(UUID portfolioId, String portfolioName, BigDecimal grossExposure, BigDecimal netExposure) {
    }

    public record StressScenarioDto(UUID scenarioId, AegisEnums.ScenarioType scenarioType, BigDecimal shockMagnitude) {
    }

    public record StressResultDto(UUID scenarioId, UUID portfolioId, BigDecimal projectedLoss, String summary) {
    }

    public record AlertDto(UUID alertId, UUID entityId, AegisEnums.AlertSeverity severity, String message) {
    }

    public record CaseRecordDto(UUID caseId, UUID alertId, AegisEnums.CaseStatus status, String assignedTo) {
    }
}
