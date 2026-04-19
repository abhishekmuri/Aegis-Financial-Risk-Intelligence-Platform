package com.aegis.platform.stress;

import com.aegis.platform.common.adapters.out.persistence.AegisPersistenceMapper;
import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.persistence.PortfolioSnapshotJpaRepository;
import com.aegis.platform.common.persistence.StressResultJpaRepository;
import com.aegis.platform.common.persistence.StressScenarioJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

interface StressStateStore {

    void saveScenario(AegisDomainModels.StressScenario scenario);

    void saveResult(AegisDomainModels.StressResult result);

    Optional<AegisDomainModels.StressResult> getResult(UUID portfolioId);

    void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot);

    Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId);

    void saveMarketAdjustment(UUID portfolioId, BigDecimal adjustment);

    BigDecimal getMarketAdjustment(UUID portfolioId);

    void saveMacroIndicator(String indicator, BigDecimal value);

    Map<String, BigDecimal> getMacroIndicators();
}

final class InMemoryStressStateStore implements StressStateStore {

    private final Map<UUID, AegisDomainModels.StressResult> results = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.PortfolioSnapshot> portfolioSnapshots = new ConcurrentHashMap<>();
    private final Map<UUID, BigDecimal> marketAdjustments = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> macroIndicators = new ConcurrentHashMap<>();

    @Override
    public void saveScenario(AegisDomainModels.StressScenario scenario) {
    }

    @Override
    public void saveResult(AegisDomainModels.StressResult result) {
        results.put(result.portfolioId(), result);
    }

    @Override
    public Optional<AegisDomainModels.StressResult> getResult(UUID portfolioId) {
        return Optional.ofNullable(results.get(portfolioId));
    }

    @Override
    public void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot) {
        portfolioSnapshots.put(snapshot.portfolioId(), snapshot);
    }

    @Override
    public Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId) {
        return Optional.ofNullable(portfolioSnapshots.get(portfolioId));
    }

    @Override
    public void saveMarketAdjustment(UUID portfolioId, BigDecimal adjustment) {
        marketAdjustments.put(portfolioId, adjustment);
    }

    @Override
    public BigDecimal getMarketAdjustment(UUID portfolioId) {
        return marketAdjustments.getOrDefault(portfolioId, BigDecimal.ZERO);
    }

    @Override
    public void saveMacroIndicator(String indicator, BigDecimal value) {
        macroIndicators.put(indicator, value);
    }

    @Override
    public Map<String, BigDecimal> getMacroIndicators() {
        return Map.copyOf(macroIndicators);
    }
}

@Component
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
final class PersistentStressStateStore implements StressStateStore {

    private static final String RESULT_NAMESPACE = "stress-result";
    private static final String SNAPSHOT_NAMESPACE = "stress-portfolio";
    private static final String MARKET_NAMESPACE = "stress-market-adjustment";
    private static final String MACRO_NAMESPACE = "stress-macro";
    private static final String MACRO_STATE_KEY = "all";

    private final StressScenarioJpaRepository stressScenarioRepository;
    private final StressResultJpaRepository stressResultRepository;
    private final PortfolioSnapshotJpaRepository portfolioSnapshotRepository;
    private final DistributedStateCache distributedStateCache;

    PersistentStressStateStore(
            StressScenarioJpaRepository stressScenarioRepository,
            StressResultJpaRepository stressResultRepository,
            PortfolioSnapshotJpaRepository portfolioSnapshotRepository,
            DistributedStateCache distributedStateCache
    ) {
        this.stressScenarioRepository = stressScenarioRepository;
        this.stressResultRepository = stressResultRepository;
        this.portfolioSnapshotRepository = portfolioSnapshotRepository;
        this.distributedStateCache = distributedStateCache;
    }

    @Override
    public void saveScenario(AegisDomainModels.StressScenario scenario) {
        stressScenarioRepository.save(AegisPersistenceMapper.toEntity(scenario));
    }

    @Override
    public void saveResult(AegisDomainModels.StressResult result) {
        stressResultRepository.save(AegisPersistenceMapper.toEntity(result));
        distributedStateCache.put(RESULT_NAMESPACE, result.portfolioId().toString(), result, Duration.ofDays(7));
    }

    @Override
    public Optional<AegisDomainModels.StressResult> getResult(UUID portfolioId) {
        return distributedStateCache.get(RESULT_NAMESPACE, portfolioId.toString(), AegisDomainModels.StressResult.class)
                .or(() -> stressResultRepository.findTopByPortfolioIdOrderByCompletedAtDesc(portfolioId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(result -> {
                            distributedStateCache.put(RESULT_NAMESPACE, portfolioId.toString(), result, Duration.ofDays(7));
                            return result;
                        }));
    }

    @Override
    public void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot) {
        portfolioSnapshotRepository.save(AegisPersistenceMapper.toEntity(snapshot));
        distributedStateCache.put(SNAPSHOT_NAMESPACE, snapshot.portfolioId().toString(), snapshot, Duration.ofDays(7));
    }

    @Override
    public Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId) {
        return distributedStateCache.get(SNAPSHOT_NAMESPACE, portfolioId.toString(), AegisDomainModels.PortfolioSnapshot.class)
                .or(() -> portfolioSnapshotRepository.findTopByPortfolioIdOrderByCapturedAtDesc(portfolioId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(snapshot -> {
                            distributedStateCache.put(SNAPSHOT_NAMESPACE, portfolioId.toString(), snapshot, Duration.ofDays(7));
                            return snapshot;
                        }));
    }

    @Override
    public void saveMarketAdjustment(UUID portfolioId, BigDecimal adjustment) {
        distributedStateCache.put(MARKET_NAMESPACE, portfolioId.toString(), adjustment, Duration.ofDays(7));
    }

    @Override
    public BigDecimal getMarketAdjustment(UUID portfolioId) {
        return distributedStateCache.get(MARKET_NAMESPACE, portfolioId.toString(), BigDecimal.class).orElse(BigDecimal.ZERO);
    }

    @Override
    public void saveMacroIndicator(String indicator, BigDecimal value) {
        distributedStateCache.put(MACRO_NAMESPACE, indicator, value, Duration.ofDays(7));
        Map<String, BigDecimal> current = new ConcurrentHashMap<>(getMacroIndicators());
        current.put(indicator, value);
        distributedStateCache.put(MACRO_NAMESPACE, MACRO_STATE_KEY, current, Duration.ofDays(7));
    }

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, BigDecimal> getMacroIndicators() {
        return distributedStateCache.get(MACRO_NAMESPACE, MACRO_STATE_KEY, Map.class)
                .map(map -> (Map<String, BigDecimal>) map)
                .orElse(Map.of());
    }
}
