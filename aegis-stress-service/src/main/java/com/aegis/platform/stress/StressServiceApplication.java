package com.aegis.platform.stress;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.IdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import com.aegis.platform.common.messaging.ReliableKafkaConsumerSupport;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.aegis.platform.common.security.AegisAuthorities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform"
)
public class StressServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(StressServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/stress")
class StressController {

    private final StressTestingUseCase stressTestingUseCase;

    StressController(StressTestingUseCase stressTestingUseCase) {
        this.stressTestingUseCase = stressTestingUseCase;
    }

    @PostMapping("/run")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.STRESS_EXECUTE + "')")
    AegisDomainModels.StressResult run(@Valid @RequestBody StressRequest request) {
        return stressTestingUseCase.runScenario(request.scenario(), request.portfolioSnapshot());
    }

    @GetMapping("/scenarios")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.STRESS_READ + "')")
    List<AegisDomainModels.StressScenario> listScenarios() {
        return stressTestingUseCase.listScenarios();
    }

    @GetMapping("/results/{portfolioId}")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.STRESS_READ + "')")
    AegisDomainModels.StressResult getResult(@PathVariable UUID portfolioId) {
        return stressTestingUseCase.getResult(portfolioId);
    }
}

interface StressTestingUseCase {
    AegisDomainModels.StressResult runScenario(AegisDomainModels.StressScenario scenario, AegisDomainModels.PortfolioSnapshot snapshot);

    List<AegisDomainModels.StressScenario> listScenarios();

    AegisDomainModels.StressResult getResult(UUID portfolioId);
}

@Service
class DefaultStressTestingService extends ReliableKafkaConsumerSupport<AegisEventContracts.StressScenarioRequestEvent>
        implements StressTestingUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultStressTestingService.class);

    private final ScenarioRunnerFactory scenarioRunnerFactory;
    private final ReinforcementLearningPolicyAdapter reinforcementLearningPolicyAdapter;
    private final KafkaEventPublisher eventPublisher;
    private final IdempotencyStore idempotencyStore;
    private final StressStateStore stressStateStore;
    private final Map<UUID, AegisDomainModels.StressResult> resultCache = new ConcurrentHashMap<>();
    private final Map<UUID, BigDecimal> marketStressAdjustments = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.PortfolioSnapshot> portfolioSnapshots = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> macroIndicators = new ConcurrentHashMap<>();

    DefaultStressTestingService(
            IdempotencyStore idempotencyStore,
            ScenarioRunnerFactory scenarioRunnerFactory,
            ReinforcementLearningPolicyAdapter reinforcementLearningPolicyAdapter,
            KafkaEventPublisher eventPublisher
    ) {
        this(idempotencyStore, scenarioRunnerFactory, reinforcementLearningPolicyAdapter, eventPublisher, new InMemoryStressStateStore());
    }

    @Autowired
    DefaultStressTestingService(
            IdempotencyStore idempotencyStore,
            ScenarioRunnerFactory scenarioRunnerFactory,
            ReinforcementLearningPolicyAdapter reinforcementLearningPolicyAdapter,
            KafkaEventPublisher eventPublisher,
            StressStateStore stressStateStore
    ) {
        super(idempotencyStore);
        this.idempotencyStore = idempotencyStore;
        this.scenarioRunnerFactory = scenarioRunnerFactory;
        this.reinforcementLearningPolicyAdapter = reinforcementLearningPolicyAdapter;
        this.eventPublisher = eventPublisher;
        this.stressStateStore = stressStateStore;
    }

    @Override
    public AegisDomainModels.StressResult runScenario(AegisDomainModels.StressScenario scenario, AegisDomainModels.PortfolioSnapshot snapshot) {
        AegisDomainModels.PortfolioSnapshot effectiveSnapshot = latestSnapshot(snapshot);
        portfolioSnapshots.put(effectiveSnapshot.portfolioId(), effectiveSnapshot);
        AegisDomainModels.StressScenario calibratedScenario = calibrateScenario(scenario, effectiveSnapshot);
        stressStateStore.saveScenario(calibratedScenario);
        AegisDomainModels.StressResult result = scenarioRunnerFactory.runnerFor(calibratedScenario.scenarioType()).run(calibratedScenario, effectiveSnapshot);
        resultCache.put(effectiveSnapshot.portfolioId(), result);
        stressStateStore.saveResult(result);
        return result;
    }

    @Override
    public List<AegisDomainModels.StressScenario> listScenarios() {
        return java.util.Arrays.stream(AegisEnums.ScenarioType.values())
                .map(type -> new AegisDomainModels.StressScenario(
                        UUID.randomUUID(),
                        type,
                        type.name(),
                        AegisEnums.StressLevel.BASELINE,
                        BigDecimal.valueOf(0.20),
                        Instant.now()
                ))
                .toList();
    }

    @Override
    public AegisDomainModels.StressResult getResult(UUID portfolioId) {
        return stressStateStore.getResult(portfolioId).orElseGet(() -> resultCache.getOrDefault(portfolioId,
                new AegisDomainModels.StressResult(UUID.randomUUID(), portfolioId, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                        AegisEnums.StressLevel.BASELINE, Instant.now(), "No result found")));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.STRESS_SCENARIO_REQUEST, groupId = "aegis-stress-service")
    void onStressRequest(ConsumerRecord<String, AegisEventContracts.StressScenarioRequestEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            publishScenarioOutcome(payload.scenario(), payload.portfolioSnapshot(), correlationId, idempotencyKey, "stress-request");
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.MARKET_NORMALIZED, groupId = "aegis-stress-service-market")
    void onMarketData(ConsumerRecord<String, AegisEventContracts.MarketNormalizedEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.MarketNormalizedEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) -> {
            BigDecimal adjustment = marketAdjustment(payload.marketMoves());
            marketStressAdjustments.put(payload.portfolioId(), adjustment);
            stressStateStore.saveMarketAdjustment(payload.portfolioId(), adjustment);
            logger.info("Market data received for portfolio {}: adjustment={}", payload.portfolioId(), adjustment);
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.MACRO_INDICATORS, groupId = "aegis-stress-service-macro")
    void onMacroIndicator(ConsumerRecord<String, AegisEventContracts.MacroIndicatorEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.MacroIndicatorEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) -> {
            String indicator = normalizeIndicatorName(payload.indicator());
            macroIndicators.put(indicator, payload.value());
            stressStateStore.saveMacroIndicator(indicator, payload.value());
            logger.info("Macro indicator received: {}={}", payload.indicator(), payload.value());
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.RISK_PORTFOLIO_SNAPSHOT, groupId = "aegis-stress-service-portfolio")
    void onPortfolioSnapshot(ConsumerRecord<String, AegisEventContracts.PortfolioRiskSnapshotEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.PortfolioRiskSnapshotEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) -> {
            portfolioSnapshots.put(payload.snapshot().portfolioId(), payload.snapshot());
            stressStateStore.savePortfolioSnapshot(payload.snapshot());
            AegisDomainModels.StressScenario automatedScenario = defaultScenarioFor(payload.snapshot());
            publishScenarioOutcome(automatedScenario, payload.snapshot(), correlationId, idempotencyKey, "portfolio-snapshot");
        });
    }

    private void publishScenarioOutcome(
            AegisDomainModels.StressScenario scenario,
            AegisDomainModels.PortfolioSnapshot snapshot,
            String correlationId,
            String idempotencyKey,
            String source
    ) {
        AegisDomainModels.PortfolioSnapshot effectiveSnapshot = latestSnapshot(snapshot);
        AegisDomainModels.StressResult result = runScenario(scenario, effectiveSnapshot);
        AegisEventContracts.EventMetadata metadata =
                new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-stress-service");
        eventPublisher.publish(KafkaTopics.STRESS_SCENARIO_RESULT, result.portfolioId().toString(),
                new AegisEventContracts.StressScenarioResultEvent(metadata, result), metadata);

        AegisDomainModels.StressRecommendation recommendation =
                reinforcementLearningPolicyAdapter.recommend(scenario, effectiveSnapshot, result);
        eventPublisher.publish(KafkaTopics.STRESS_RECOMMENDATION, recommendation.portfolioId().toString(),
                new AegisEventContracts.StressRecommendationEvent(metadata, recommendation), metadata);
        logger.info("Published stress outputs for portfolio {} from {}", effectiveSnapshot.portfolioId(), source);
    }

    private AegisDomainModels.PortfolioSnapshot latestSnapshot(AegisDomainModels.PortfolioSnapshot snapshot) {
        AegisDomainModels.PortfolioSnapshot currentFromStore = stressStateStore.getPortfolioSnapshot(snapshot.portfolioId()).orElse(null);
        AegisDomainModels.PortfolioSnapshot latest = portfolioSnapshots.compute(snapshot.portfolioId(), (portfolioId, current) -> {
            AegisDomainModels.PortfolioSnapshot effectiveCurrent = current;
            if (effectiveCurrent == null && currentFromStore != null) {
                effectiveCurrent = currentFromStore;
            }
            if (current == null || snapshot.capturedAt().isAfter(current.capturedAt())) {
                return snapshot;
            }
            return effectiveCurrent;
        });
        stressStateStore.savePortfolioSnapshot(latest);
        return latest;
    }

    private AegisDomainModels.StressScenario calibrateScenario(
            AegisDomainModels.StressScenario scenario,
        AegisDomainModels.PortfolioSnapshot snapshot
    ) {
        BigDecimal marketAdjustment = marketStressAdjustments.getOrDefault(
                snapshot.portfolioId(),
                stressStateStore.getMarketAdjustment(snapshot.portfolioId())
        );
        BigDecimal macroAdjustment = macroAdjustment();
        BigDecimal balanceSheetAdjustment = balanceSheetAdjustment(snapshot);
        BigDecimal adjustment = marketAdjustment.add(macroAdjustment).add(balanceSheetAdjustment)
                .min(BigDecimal.valueOf(0.80))
                .setScale(4, RoundingMode.HALF_UP);
        if (adjustment.compareTo(BigDecimal.ZERO) <= 0) {
            logger.debug("No calibration input for portfolio {}, using default scenario", snapshot.portfolioId());
            return scenario;
        }
        BigDecimal adjustedShockMagnitude = scenario.shockMagnitude().add(adjustment).min(BigDecimal.ONE).setScale(4, RoundingMode.HALF_UP);
        AegisEnums.StressLevel elevatedLevel = elevateStressLevel(scenario.stressLevel(), adjustment);
        logger.info(
                "Calibrated scenario for portfolio {}: market={}, macro={}, balanceSheet={}, shockMagnitude {} -> {}, stressLevel {} -> {}",
                snapshot.portfolioId(),
                marketAdjustment,
                macroAdjustment,
                balanceSheetAdjustment,
                scenario.shockMagnitude(),
                adjustedShockMagnitude,
                scenario.stressLevel(),
                elevatedLevel
        );
        return new AegisDomainModels.StressScenario(
                scenario.scenarioId(),
                scenario.scenarioType(),
                scenario.name(),
                elevatedLevel,
                adjustedShockMagnitude,
                scenario.requestedAt()
        );
    }

    private AegisDomainModels.StressScenario defaultScenarioFor(AegisDomainModels.PortfolioSnapshot snapshot) {
        BigDecimal marketAdjustment = marketStressAdjustments.getOrDefault(snapshot.portfolioId(), BigDecimal.ZERO);
        BigDecimal macroAdjustment = macroAdjustment();
        BigDecimal liquidityRatio = safeDivide(snapshot.liquidityBuffer(), snapshot.grossExposure());
        AegisEnums.ScenarioType scenarioType;
        if (marketAdjustment.compareTo(BigDecimal.valueOf(0.15)) >= 0) {
            scenarioType = AegisEnums.ScenarioType.MARKET_SHOCK;
        } else if (liquidityRatio.compareTo(BigDecimal.valueOf(0.12)) < 0) {
            scenarioType = AegisEnums.ScenarioType.LIQUIDITY_SHOCK;
        } else if (macroAdjustment.compareTo(BigDecimal.valueOf(0.07)) >= 0) {
            scenarioType = AegisEnums.ScenarioType.REGULATORY_SHOCK;
        } else {
            scenarioType = AegisEnums.ScenarioType.FRAUD_WAVE;
        }
        BigDecimal baseShock = BigDecimal.valueOf(0.18)
                .add(marketAdjustment.multiply(BigDecimal.valueOf(0.40)))
                .add(macroAdjustment.multiply(BigDecimal.valueOf(0.30)))
                .setScale(4, RoundingMode.HALF_UP)
                .min(BigDecimal.valueOf(0.85));
        return new AegisDomainModels.StressScenario(
                UUID.nameUUIDFromBytes((snapshot.portfolioId() + ":" + scenarioType.name()).getBytes()),
                scenarioType,
                "Auto-" + scenarioType.name(),
                elevateStressLevel(AegisEnums.StressLevel.BASELINE, marketAdjustment.add(macroAdjustment)),
                baseShock,
                Instant.now()
        );
    }

    private BigDecimal marketAdjustment(Map<String, BigDecimal> marketMoves) {
        if (marketMoves == null || marketMoves.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal totalMove = marketMoves.values().stream()
                .map(BigDecimal::abs)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return totalMove.divide(BigDecimal.valueOf(marketMoves.size()), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal macroAdjustment() {
        if (macroIndicators.isEmpty()) {
            macroIndicators.putAll(stressStateStore.getMacroIndicators());
        }
        if (macroIndicators.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal total = macroIndicators.entrySet().stream()
                .map(entry -> normalizeMacroValue(entry.getKey(), entry.getValue()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.divide(BigDecimal.valueOf(macroIndicators.size()), 4, RoundingMode.HALF_UP);
    }

    private BigDecimal balanceSheetAdjustment(AegisDomainModels.PortfolioSnapshot snapshot) {
        BigDecimal leverageRatio = safeDivide(snapshot.netExposure(), snapshot.grossExposure());
        BigDecimal liquidityRatio = safeDivide(snapshot.liquidityBuffer(), snapshot.grossExposure());
        BigDecimal adjustment = BigDecimal.ZERO;
        if (leverageRatio.compareTo(BigDecimal.valueOf(0.80)) >= 0) {
            adjustment = adjustment.add(BigDecimal.valueOf(0.05));
        }
        if (liquidityRatio.compareTo(BigDecimal.valueOf(0.10)) < 0) {
            adjustment = adjustment.add(BigDecimal.valueOf(0.09));
        } else if (liquidityRatio.compareTo(BigDecimal.valueOf(0.18)) < 0) {
            adjustment = adjustment.add(BigDecimal.valueOf(0.04));
        }
        return adjustment.setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizeMacroValue(String indicator, BigDecimal value) {
        BigDecimal absolute = value.abs();
        if (indicator.contains("gdp") && value.compareTo(BigDecimal.ZERO) > 0) {
            return BigDecimal.ZERO;
        }
        if (indicator.contains("inflation") || indicator.contains("cpi") || indicator.contains("rate")) {
            return absolute.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP).min(BigDecimal.valueOf(0.15));
        }
        if (indicator.contains("unemployment")) {
            return absolute.divide(BigDecimal.valueOf(120), 4, RoundingMode.HALF_UP).min(BigDecimal.valueOf(0.12));
        }
        return absolute.divide(BigDecimal.valueOf(150), 4, RoundingMode.HALF_UP).min(BigDecimal.valueOf(0.10));
    }

    private BigDecimal safeDivide(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }

    private String normalizeIndicatorName(String indicator) {
        return indicator == null ? "unknown" : indicator.trim().toLowerCase();
    }

    private AegisEnums.StressLevel elevateStressLevel(AegisEnums.StressLevel current, BigDecimal adjustment) {
        if (adjustment.compareTo(BigDecimal.valueOf(0.25)) >= 0) {
            return AegisEnums.StressLevel.SEVERE;
        }
        if (adjustment.compareTo(BigDecimal.valueOf(0.10)) >= 0 && current == AegisEnums.StressLevel.BASELINE) {
            return AegisEnums.StressLevel.ELEVATED;
        }
        return current;
    }
}

interface ScenarioRunner {
    AegisEnums.ScenarioType scenarioType();

    AegisDomainModels.StressResult run(AegisDomainModels.StressScenario scenario, AegisDomainModels.PortfolioSnapshot snapshot);
}

abstract class TypedScenarioRunner implements ScenarioRunner {

    @Override
    public AegisDomainModels.StressResult run(AegisDomainModels.StressScenario scenario, AegisDomainModels.PortfolioSnapshot snapshot) {
        BigDecimal projectedLoss = snapshot.netExposure().multiply(lossFactor(scenario));
        BigDecimal capitalImpact = projectedLoss.multiply(BigDecimal.valueOf(0.60)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal liquidityImpact = snapshot.liquidityBuffer().multiply(liquidityFactor(scenario)).setScale(2, RoundingMode.HALF_UP);
        return new AegisDomainModels.StressResult(
                scenario.scenarioId(),
                snapshot.portfolioId(),
                projectedLoss.setScale(2, RoundingMode.HALF_UP),
                capitalImpact,
                liquidityImpact,
                scenario.stressLevel(),
                Instant.now(),
                summary(projectedLoss, liquidityImpact)
        );
    }

    protected abstract BigDecimal lossFactor(AegisDomainModels.StressScenario scenario);

    protected abstract BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario);

    protected String summary(BigDecimal projectedLoss, BigDecimal liquidityImpact) {
        return "Deterministic scenario completed with projected loss " + projectedLoss.setScale(2, RoundingMode.HALF_UP)
                + " and liquidity impact " + liquidityImpact.setScale(2, RoundingMode.HALF_UP);
    }
}

@Component
class MarketShockScenarioRunner extends TypedScenarioRunner {

    @Override
    public AegisEnums.ScenarioType scenarioType() {
        return AegisEnums.ScenarioType.MARKET_SHOCK;
    }

    @Override
    protected BigDecimal lossFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.90)).add(BigDecimal.valueOf(0.08));
    }

    @Override
    protected BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.35)).add(BigDecimal.valueOf(0.06));
    }
}

@Component
class LiquidityShockScenarioRunner extends TypedScenarioRunner {

    @Override
    public AegisEnums.ScenarioType scenarioType() {
        return AegisEnums.ScenarioType.LIQUIDITY_SHOCK;
    }

    @Override
    protected BigDecimal lossFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.55)).add(BigDecimal.valueOf(0.05));
    }

    @Override
    protected BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.80)).add(BigDecimal.valueOf(0.10));
    }
}

@Component
class CounterpartyFailureScenarioRunner extends TypedScenarioRunner {

    @Override
    public AegisEnums.ScenarioType scenarioType() {
        return AegisEnums.ScenarioType.COUNTERPARTY_FAILURE;
    }

    @Override
    protected BigDecimal lossFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.70)).add(BigDecimal.valueOf(0.09));
    }

    @Override
    protected BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.45)).add(BigDecimal.valueOf(0.04));
    }
}

@Component
class RegulatoryShockScenarioRunner extends TypedScenarioRunner {

    @Override
    public AegisEnums.ScenarioType scenarioType() {
        return AegisEnums.ScenarioType.REGULATORY_SHOCK;
    }

    @Override
    protected BigDecimal lossFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.42)).add(BigDecimal.valueOf(0.07));
    }

    @Override
    protected BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.30)).add(BigDecimal.valueOf(0.03));
    }
}

@Component
class FraudWaveScenarioRunner extends TypedScenarioRunner {

    @Override
    public AegisEnums.ScenarioType scenarioType() {
        return AegisEnums.ScenarioType.FRAUD_WAVE;
    }

    @Override
    protected BigDecimal lossFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.60)).add(BigDecimal.valueOf(0.11));
    }

    @Override
    protected BigDecimal liquidityFactor(AegisDomainModels.StressScenario scenario) {
        return scenario.shockMagnitude().multiply(BigDecimal.valueOf(0.25)).add(BigDecimal.valueOf(0.02));
    }
}

@Component
class ScenarioRunnerFactory {

    private final List<ScenarioRunner> runners;

    ScenarioRunnerFactory(List<ScenarioRunner> runners) {
        this.runners = runners;
    }

    ScenarioRunner runnerFor(AegisEnums.ScenarioType scenarioType) {
        return runners.stream()
                .filter(runner -> runner.scenarioType() == scenarioType)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported scenario type " + scenarioType));
    }
}

interface ReinforcementLearningPolicyAdapter {
    AegisDomainModels.StressRecommendation recommend(
            AegisDomainModels.StressScenario scenario,
            AegisDomainModels.PortfolioSnapshot snapshot,
            AegisDomainModels.StressResult result
    );
}

@Component
class DeterministicRecommendationAdapter implements ReinforcementLearningPolicyAdapter {

    @Override
    public AegisDomainModels.StressRecommendation recommend(
            AegisDomainModels.StressScenario scenario,
            AegisDomainModels.PortfolioSnapshot snapshot,
            AegisDomainModels.StressResult result
    ) {
        AegisEnums.DecisionStatus action = result.projectedLoss().compareTo(snapshot.netExposure().multiply(BigDecimal.valueOf(0.30))) >= 0
                ? AegisEnums.DecisionStatus.ESCALATE
                : result.projectedLoss().compareTo(snapshot.netExposure().multiply(BigDecimal.valueOf(0.18))) >= 0
                ? AegisEnums.DecisionStatus.HOLD
                : AegisEnums.DecisionStatus.REVIEW;
        return new AegisDomainModels.StressRecommendation(
                scenario.scenarioId(),
                snapshot.portfolioId(),
                action,
                "Deterministic recommendation; replaceable with RL policy adapter later",
                Instant.now()
        );
    }
}

record StressRequest(
        @NotNull AegisDomainModels.StressScenario scenario,
        @NotNull AegisDomainModels.PortfolioSnapshot portfolioSnapshot
) {
}
