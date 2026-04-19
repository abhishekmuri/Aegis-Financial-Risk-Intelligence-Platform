package com.aegis.platform.common.persistence;

import com.aegis.platform.common.adapters.out.persistence.AegisEntities;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface StressScenarioJpaRepository extends JpaRepository<AegisEntities.StressScenarioEntity, UUID> {
}
