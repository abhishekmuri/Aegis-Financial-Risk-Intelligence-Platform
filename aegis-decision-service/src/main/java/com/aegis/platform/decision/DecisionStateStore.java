package com.aegis.platform.decision;

import com.aegis.platform.common.adapters.out.persistence.AegisPersistenceMapper;
import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.persistence.DecisionJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

interface DecisionStateStore {

    void saveDecision(AegisDomainModels.Decision decision);

    Optional<AegisDomainModels.Decision> findDecision(UUID transactionId);

    void saveStressLevel(UUID portfolioId, AegisEnums.StressLevel stressLevel);

    AegisEnums.StressLevel findStressLevel(UUID portfolioId);
}

final class InMemoryDecisionStateStore implements DecisionStateStore {

    private final Map<UUID, AegisDomainModels.Decision> decisions = new ConcurrentHashMap<>();
    private final Map<UUID, AegisEnums.StressLevel> stressLevels = new ConcurrentHashMap<>();

    @Override
    public void saveDecision(AegisDomainModels.Decision decision) {
        decisions.put(decision.transactionId(), decision);
    }

    @Override
    public Optional<AegisDomainModels.Decision> findDecision(UUID transactionId) {
        return Optional.ofNullable(decisions.get(transactionId));
    }

    @Override
    public void saveStressLevel(UUID portfolioId, AegisEnums.StressLevel stressLevel) {
        stressLevels.put(portfolioId, stressLevel);
    }

    @Override
    public AegisEnums.StressLevel findStressLevel(UUID portfolioId) {
        return stressLevels.getOrDefault(portfolioId, AegisEnums.StressLevel.BASELINE);
    }
}

@Component
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
final class PersistentDecisionStateStore implements DecisionStateStore {

    private static final String DECISION_NAMESPACE = "decision";
    private static final String STRESS_NAMESPACE = "portfolio-stress";

    private final DecisionJpaRepository decisionRepository;
    private final DistributedStateCache distributedStateCache;

    PersistentDecisionStateStore(DecisionJpaRepository decisionRepository, DistributedStateCache distributedStateCache) {
        this.decisionRepository = decisionRepository;
        this.distributedStateCache = distributedStateCache;
    }

    @Override
    public void saveDecision(AegisDomainModels.Decision decision) {
        decisionRepository.save(AegisPersistenceMapper.toEntity(decision));
        distributedStateCache.put(DECISION_NAMESPACE, decision.transactionId().toString(), decision, Duration.ofHours(6));
    }

    @Override
    public Optional<AegisDomainModels.Decision> findDecision(UUID transactionId) {
        return distributedStateCache.get(DECISION_NAMESPACE, transactionId.toString(), AegisDomainModels.Decision.class)
                .or(() -> decisionRepository.findByTransactionId(transactionId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(decision -> {
                            distributedStateCache.put(DECISION_NAMESPACE, transactionId.toString(), decision, Duration.ofHours(6));
                            return decision;
                        }));
    }

    @Override
    public void saveStressLevel(UUID portfolioId, AegisEnums.StressLevel stressLevel) {
        distributedStateCache.put(STRESS_NAMESPACE, portfolioId.toString(), stressLevel.name(), Duration.ofHours(2));
    }

    @Override
    public AegisEnums.StressLevel findStressLevel(UUID portfolioId) {
        return distributedStateCache.get(STRESS_NAMESPACE, portfolioId.toString(), String.class)
                .map(AegisEnums.StressLevel::valueOf)
                .orElse(AegisEnums.StressLevel.BASELINE);
    }
}
