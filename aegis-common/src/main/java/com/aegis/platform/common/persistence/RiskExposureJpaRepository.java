package com.aegis.platform.common.persistence;

import com.aegis.platform.common.adapters.out.persistence.AegisEntities;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface RiskExposureJpaRepository extends JpaRepository<AegisEntities.RiskExposureEntity, UUID> {

    Optional<AegisEntities.RiskExposureEntity> findTopByPortfolioIdOrderByCalculatedAtDesc(UUID portfolioId);
}
