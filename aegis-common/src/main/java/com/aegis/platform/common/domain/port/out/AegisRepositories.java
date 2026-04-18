package com.aegis.platform.common.domain.port.out;

import com.aegis.platform.common.adapters.out.persistence.AegisEntities;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AegisRepositories {

    interface TransactionRepository extends JpaRepository<AegisEntities.TransactionEntity, UUID> {
    }

    interface CustomerProfileRepository extends JpaRepository<AegisEntities.CustomerProfileEntity, UUID> {
    }

    interface MerchantProfileRepository extends JpaRepository<AegisEntities.MerchantProfileEntity, UUID> {
    }

    interface FraudScoreRepository extends JpaRepository<AegisEntities.FraudScoreEntity, UUID> {
    }

    interface DecisionRepository extends JpaRepository<AegisEntities.DecisionEntity, UUID> {
    }

    interface RiskExposureRepository extends JpaRepository<AegisEntities.RiskExposureEntity, UUID> {
    }

    interface PortfolioSnapshotRepository extends JpaRepository<AegisEntities.PortfolioSnapshotEntity, UUID> {
    }

    interface StressScenarioRepository extends JpaRepository<AegisEntities.StressScenarioEntity, UUID> {
    }

    interface StressResultRepository extends JpaRepository<AegisEntities.StressResultEntity, UUID> {
    }

    interface AlertRepository extends JpaRepository<AegisEntities.AlertEntity, UUID> {
    }

    interface CaseRecordRepository extends JpaRepository<AegisEntities.CaseRecordEntity, UUID> {
    }
}
