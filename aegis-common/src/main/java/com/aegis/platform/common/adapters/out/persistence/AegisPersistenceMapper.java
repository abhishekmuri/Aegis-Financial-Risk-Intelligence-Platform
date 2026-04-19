package com.aegis.platform.common.adapters.out.persistence;

import com.aegis.platform.common.domain.AegisDomainModels;

import java.util.UUID;

public final class AegisPersistenceMapper {

    private AegisPersistenceMapper() {
    }

    public static AegisEntities.DecisionEntity toEntity(AegisDomainModels.Decision decision) {
        AegisEntities.DecisionEntity entity = new AegisEntities.DecisionEntity();
        entity.id = decision.transactionId();
        entity.transactionId = decision.transactionId();
        entity.decisionStatus = decision.decisionStatus();
        entity.riskLevel = decision.riskLevel();
        entity.stressLevel = decision.stressLevel();
        entity.policyName = decision.policyName();
        entity.rationale = decision.rationale();
        entity.decidedAt = decision.decidedAt();
        return entity;
    }

    public static AegisDomainModels.Decision toDomain(AegisEntities.DecisionEntity entity) {
        return new AegisDomainModels.Decision(
                entity.transactionId,
                entity.decisionStatus,
                entity.riskLevel,
                entity.stressLevel,
                entity.policyName,
                entity.rationale,
                entity.decidedAt
        );
    }

    public static AegisEntities.AlertEntity toEntity(AegisDomainModels.Alert alert) {
        AegisEntities.AlertEntity entity = new AegisEntities.AlertEntity();
        entity.id = alert.alertId();
        entity.entityId = alert.entityId();
        entity.entityType = alert.entityType();
        entity.severity = alert.severity();
        entity.message = alert.message();
        entity.createdAt = alert.createdAt();
        entity.acknowledged = alert.acknowledged();
        return entity;
    }

    public static AegisDomainModels.Alert toDomain(AegisEntities.AlertEntity entity) {
        return new AegisDomainModels.Alert(
                entity.id,
                entity.entityId,
                entity.entityType,
                entity.severity,
                entity.message,
                entity.createdAt,
                entity.acknowledged
        );
    }

    public static AegisEntities.CaseRecordEntity toEntity(AegisDomainModels.CaseRecord caseRecord) {
        AegisEntities.CaseRecordEntity entity = new AegisEntities.CaseRecordEntity();
        entity.id = caseRecord.caseId();
        entity.alertId = caseRecord.alertId();
        entity.status = caseRecord.status();
        entity.assignedTo = caseRecord.assignedTo();
        entity.notes = caseRecord.notes();
        entity.openedAt = caseRecord.openedAt();
        return entity;
    }

    public static AegisDomainModels.CaseRecord toDomain(AegisEntities.CaseRecordEntity entity) {
        return new AegisDomainModels.CaseRecord(
                entity.id,
                entity.alertId,
                entity.status,
                entity.assignedTo,
                entity.notes,
                entity.openedAt
        );
    }

    public static AegisEntities.RiskExposureEntity toEntity(AegisDomainModels.RiskExposure exposure) {
        AegisEntities.RiskExposureEntity entity = new AegisEntities.RiskExposureEntity();
        entity.id = UUID.randomUUID();
        entity.portfolioId = exposure.portfolioId();
        entity.expectedLoss = exposure.expectedLoss();
        entity.valueAtRisk = exposure.valueAtRisk();
        entity.liquidityStress = exposure.liquidityStress();
        entity.operationalRisk = exposure.operationalRisk();
        entity.stressLevel = exposure.stressLevel();
        entity.calculatedAt = exposure.calculatedAt();
        return entity;
    }

    public static AegisDomainModels.RiskExposure toDomain(AegisEntities.RiskExposureEntity entity) {
        return new AegisDomainModels.RiskExposure(
                entity.portfolioId,
                entity.expectedLoss,
                entity.valueAtRisk,
                entity.liquidityStress,
                entity.operationalRisk,
                entity.stressLevel,
                entity.calculatedAt
        );
    }

    public static AegisEntities.PortfolioSnapshotEntity toEntity(AegisDomainModels.PortfolioSnapshot snapshot) {
        AegisEntities.PortfolioSnapshotEntity entity = new AegisEntities.PortfolioSnapshotEntity();
        entity.id = UUID.randomUUID();
        entity.portfolioId = snapshot.portfolioId();
        entity.portfolioName = snapshot.portfolioName();
        entity.grossExposure = snapshot.grossExposure();
        entity.netExposure = snapshot.netExposure();
        entity.liquidityBuffer = snapshot.liquidityBuffer();
        entity.capturedAt = snapshot.capturedAt();
        return entity;
    }

    public static AegisDomainModels.PortfolioSnapshot toDomain(AegisEntities.PortfolioSnapshotEntity entity) {
        return new AegisDomainModels.PortfolioSnapshot(
                entity.portfolioId,
                entity.portfolioName,
                entity.grossExposure,
                entity.netExposure,
                entity.liquidityBuffer,
                entity.capturedAt
        );
    }

    public static AegisEntities.StressScenarioEntity toEntity(AegisDomainModels.StressScenario scenario) {
        AegisEntities.StressScenarioEntity entity = new AegisEntities.StressScenarioEntity();
        entity.id = scenario.scenarioId();
        entity.scenarioType = scenario.scenarioType();
        entity.name = scenario.name();
        entity.stressLevel = scenario.stressLevel();
        entity.shockMagnitude = scenario.shockMagnitude();
        entity.requestedAt = scenario.requestedAt();
        return entity;
    }

    public static AegisDomainModels.StressScenario toDomain(AegisEntities.StressScenarioEntity entity) {
        return new AegisDomainModels.StressScenario(
                entity.id,
                entity.scenarioType,
                entity.name,
                entity.stressLevel,
                entity.shockMagnitude,
                entity.requestedAt
        );
    }

    public static AegisEntities.StressResultEntity toEntity(AegisDomainModels.StressResult result) {
        AegisEntities.StressResultEntity entity = new AegisEntities.StressResultEntity();
        entity.id = UUID.randomUUID();
        entity.scenarioId = result.scenarioId();
        entity.portfolioId = result.portfolioId();
        entity.projectedLoss = result.projectedLoss();
        entity.capitalImpact = result.capitalImpact();
        entity.liquidityImpact = result.liquidityImpact();
        entity.stressLevel = result.stressLevel();
        entity.completedAt = result.completedAt();
        entity.summary = result.summary();
        return entity;
    }

    public static AegisDomainModels.StressResult toDomain(AegisEntities.StressResultEntity entity) {
        return new AegisDomainModels.StressResult(
                entity.scenarioId,
                entity.portfolioId,
                entity.projectedLoss,
                entity.capitalImpact,
                entity.liquidityImpact,
                entity.stressLevel,
                entity.completedAt,
                entity.summary
        );
    }
}
