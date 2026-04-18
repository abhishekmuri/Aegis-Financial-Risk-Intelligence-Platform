package com.aegis.platform.common.messaging;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class AegisEventContracts {

    private AegisEventContracts() {
    }

    public record EventMetadata(
            String correlationId,
            String idempotencyKey,
            Instant occurredAt,
            String source
    ) {
    }

    public record RawTransactionEvent(
            EventMetadata metadata,
            UUID transactionId,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            BigDecimal amount,
            String currency,
            AegisEnums.TransactionType transactionType,
            String channel
    ) {
    }

    public record NormalizedTransactionEvent(EventMetadata metadata, AegisDomainModels.Transaction transaction) {
    }

    public record EnrichedTransactionEvent(
            EventMetadata metadata,
            AegisDomainModels.Transaction transaction,
            AegisDomainModels.CustomerProfile customerProfile,
            AegisDomainModels.MerchantProfile merchantProfile,
            Map<String, Double> derivedSignals
    ) {
    }

    public record FraudFeaturesEvent(
            EventMetadata metadata,
            UUID transactionId,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            Map<String, Double> features
    ) {
    }

    public record FraudScoreRequestEvent(
            EventMetadata metadata,
            AegisDomainModels.Transaction transaction,
            AegisDomainModels.CustomerProfile customerProfile,
            AegisDomainModels.MerchantProfile merchantProfile,
            Map<String, Double> features,
            AegisEnums.ScoringMode requestedMode
    ) {
    }

    public record FraudScoreResultEvent(
            EventMetadata metadata,
            UUID transactionId,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            AegisDomainModels.FraudScore fraudScore
    ) {
    }

    public record FraudDecisionEvent(
            EventMetadata metadata,
            UUID transactionId,
            UUID customerId,
            UUID accountId,
            UUID merchantId,
            AegisDomainModels.Decision decision
    ) {
    }

    public record RiskExposureUpdateEvent(
            EventMetadata metadata,
            UUID portfolioId,
            AegisDomainModels.RiskExposure riskExposure
    ) {
    }

    public record MarketNormalizedEvent(
            EventMetadata metadata,
            UUID portfolioId,
            Map<String, BigDecimal> marketMoves
    ) {
    }

    public record MarketRawEvent(
            EventMetadata metadata,
            String symbol,
            BigDecimal price,
            Instant asOf
    ) {
    }

    public record MacroIndicatorEvent(
            EventMetadata metadata,
            String indicator,
            BigDecimal value,
            Instant asOf
    ) {
    }

    public record DeviceEvent(
            EventMetadata metadata,
            String deviceId,
            UUID customerId,
            String channel,
            String ipAddress
    ) {
    }

    public record MerchantEvent(
            EventMetadata metadata,
            UUID merchantId,
            String name,
            AegisEnums.RiskLevel riskLevel
    ) {
    }

    public record CustomerEvent(
            EventMetadata metadata,
            UUID customerId,
            String fullName,
            AegisEnums.RiskLevel riskLevel
    ) {
    }

    public record WatchlistEvent(
            EventMetadata metadata,
            UUID customerId,
            String watchlistCode,
            boolean active
    ) {
    }

    public record StressScenarioRequestEvent(
            EventMetadata metadata,
            AegisDomainModels.StressScenario scenario,
            AegisDomainModels.PortfolioSnapshot portfolioSnapshot
    ) {
    }

    public record StressScenarioResultEvent(
            EventMetadata metadata,
            AegisDomainModels.StressResult stressResult
    ) {
    }

    public record AlertEvent(EventMetadata metadata, AegisDomainModels.Alert alert) {
    }

    public record CustomerRiskSnapshotEvent(EventMetadata metadata, AegisDomainModels.CustomerRiskSnapshot snapshot) {
    }

    public record AccountRiskSnapshotEvent(EventMetadata metadata, AegisDomainModels.AccountRiskSnapshot snapshot) {
    }

    public record MerchantRiskSnapshotEvent(EventMetadata metadata, AegisDomainModels.MerchantRiskSnapshot snapshot) {
    }

    public record PortfolioRiskSnapshotEvent(EventMetadata metadata, AegisDomainModels.PortfolioSnapshot snapshot) {
    }

    public record StressRecommendationEvent(EventMetadata metadata, AegisDomainModels.StressRecommendation recommendation) {
    }

    public record CaseEvent(EventMetadata metadata, AegisDomainModels.CaseRecord caseRecord) {
    }

    public record AuditEvent(EventMetadata metadata, String entityType, UUID entityId, String action, String detail) {
    }

    public record ModelDriftEvent(EventMetadata metadata, String modelName, BigDecimal driftScore, String detail) {
    }

    public record ModelRolloutEvent(EventMetadata metadata, String modelName, String version, String rolloutState) {
    }
}
