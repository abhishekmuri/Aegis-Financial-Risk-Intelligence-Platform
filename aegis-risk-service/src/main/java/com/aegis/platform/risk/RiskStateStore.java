package com.aegis.platform.risk;

import com.aegis.platform.common.adapters.out.persistence.AegisPersistenceMapper;
import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.persistence.PortfolioSnapshotJpaRepository;
import com.aegis.platform.common.persistence.RiskExposureJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

interface RiskStateStore {

    void saveCustomerRisk(AegisDomainModels.CustomerRiskSnapshot snapshot);

    AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(UUID customerId);

    void saveAccountRisk(AegisDomainModels.AccountRiskSnapshot snapshot);

    AegisDomainModels.AccountRiskSnapshot getAccountRisk(UUID accountId);

    void saveMerchantRisk(AegisDomainModels.MerchantRiskSnapshot snapshot);

    AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(UUID merchantId);

    void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot);

    Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId);

    void saveExposure(AegisDomainModels.RiskExposure exposure);

    Optional<AegisDomainModels.RiskExposure> getExposure(UUID portfolioId);
}

final class InMemoryRiskStateStore implements RiskStateStore {

    private final Map<UUID, AegisDomainModels.CustomerRiskSnapshot> customers = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.AccountRiskSnapshot> accounts = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.MerchantRiskSnapshot> merchants = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.PortfolioSnapshot> portfolios = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.RiskExposure> exposures = new ConcurrentHashMap<>();

    @Override
    public void saveCustomerRisk(AegisDomainModels.CustomerRiskSnapshot snapshot) {
        customers.put(snapshot.customerId(), snapshot);
    }

    @Override
    public AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(UUID customerId) {
        return customers.getOrDefault(customerId,
                new AegisDomainModels.CustomerRiskSnapshot(customerId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void saveAccountRisk(AegisDomainModels.AccountRiskSnapshot snapshot) {
        accounts.put(snapshot.accountId(), snapshot);
    }

    @Override
    public AegisDomainModels.AccountRiskSnapshot getAccountRisk(UUID accountId) {
        return accounts.getOrDefault(accountId,
                new AegisDomainModels.AccountRiskSnapshot(accountId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void saveMerchantRisk(AegisDomainModels.MerchantRiskSnapshot snapshot) {
        merchants.put(snapshot.merchantId(), snapshot);
    }

    @Override
    public AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(UUID merchantId) {
        return merchants.getOrDefault(merchantId,
                new AegisDomainModels.MerchantRiskSnapshot(merchantId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot) {
        portfolios.put(snapshot.portfolioId(), snapshot);
    }

    @Override
    public Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId) {
        return Optional.ofNullable(portfolios.get(portfolioId));
    }

    @Override
    public void saveExposure(AegisDomainModels.RiskExposure exposure) {
        exposures.put(exposure.portfolioId(), exposure);
    }

    @Override
    public Optional<AegisDomainModels.RiskExposure> getExposure(UUID portfolioId) {
        return Optional.ofNullable(exposures.get(portfolioId));
    }
}

@Component
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
final class PersistentRiskStateStore implements RiskStateStore {

    private static final Duration SNAPSHOT_TTL = Duration.ofDays(7);
    private static final String CUSTOMER_NAMESPACE = "risk-customer";
    private static final String ACCOUNT_NAMESPACE = "risk-account";
    private static final String MERCHANT_NAMESPACE = "risk-merchant";
    private static final String PORTFOLIO_NAMESPACE = "risk-portfolio";
    private static final String EXPOSURE_NAMESPACE = "risk-exposure";

    private final PortfolioSnapshotJpaRepository portfolioSnapshotRepository;
    private final RiskExposureJpaRepository riskExposureRepository;
    private final DistributedStateCache distributedStateCache;

    PersistentRiskStateStore(
            PortfolioSnapshotJpaRepository portfolioSnapshotRepository,
            RiskExposureJpaRepository riskExposureRepository,
            DistributedStateCache distributedStateCache
    ) {
        this.portfolioSnapshotRepository = portfolioSnapshotRepository;
        this.riskExposureRepository = riskExposureRepository;
        this.distributedStateCache = distributedStateCache;
    }

    @Override
    public void saveCustomerRisk(AegisDomainModels.CustomerRiskSnapshot snapshot) {
        distributedStateCache.put(CUSTOMER_NAMESPACE, snapshot.customerId().toString(), snapshot, SNAPSHOT_TTL);
    }

    @Override
    public AegisDomainModels.CustomerRiskSnapshot getCustomerRisk(UUID customerId) {
        return distributedStateCache.get(CUSTOMER_NAMESPACE, customerId.toString(), AegisDomainModels.CustomerRiskSnapshot.class)
                .orElse(new AegisDomainModels.CustomerRiskSnapshot(customerId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void saveAccountRisk(AegisDomainModels.AccountRiskSnapshot snapshot) {
        distributedStateCache.put(ACCOUNT_NAMESPACE, snapshot.accountId().toString(), snapshot, SNAPSHOT_TTL);
    }

    @Override
    public AegisDomainModels.AccountRiskSnapshot getAccountRisk(UUID accountId) {
        return distributedStateCache.get(ACCOUNT_NAMESPACE, accountId.toString(), AegisDomainModels.AccountRiskSnapshot.class)
                .orElse(new AegisDomainModels.AccountRiskSnapshot(accountId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void saveMerchantRisk(AegisDomainModels.MerchantRiskSnapshot snapshot) {
        distributedStateCache.put(MERCHANT_NAMESPACE, snapshot.merchantId().toString(), snapshot, SNAPSHOT_TTL);
    }

    @Override
    public AegisDomainModels.MerchantRiskSnapshot getMerchantRisk(UUID merchantId) {
        return distributedStateCache.get(MERCHANT_NAMESPACE, merchantId.toString(), AegisDomainModels.MerchantRiskSnapshot.class)
                .orElse(new AegisDomainModels.MerchantRiskSnapshot(merchantId, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, AegisEnums.RiskLevel.LOW, Instant.now()));
    }

    @Override
    public void savePortfolioSnapshot(AegisDomainModels.PortfolioSnapshot snapshot) {
        portfolioSnapshotRepository.save(AegisPersistenceMapper.toEntity(snapshot));
        distributedStateCache.put(PORTFOLIO_NAMESPACE, snapshot.portfolioId().toString(), snapshot, SNAPSHOT_TTL);
    }

    @Override
    public Optional<AegisDomainModels.PortfolioSnapshot> getPortfolioSnapshot(UUID portfolioId) {
        return distributedStateCache.get(PORTFOLIO_NAMESPACE, portfolioId.toString(), AegisDomainModels.PortfolioSnapshot.class)
                .or(() -> portfolioSnapshotRepository.findTopByPortfolioIdOrderByCapturedAtDesc(portfolioId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(snapshot -> {
                            distributedStateCache.put(PORTFOLIO_NAMESPACE, portfolioId.toString(), snapshot, SNAPSHOT_TTL);
                            return snapshot;
                        }));
    }

    @Override
    public void saveExposure(AegisDomainModels.RiskExposure exposure) {
        riskExposureRepository.save(AegisPersistenceMapper.toEntity(exposure));
        distributedStateCache.put(EXPOSURE_NAMESPACE, exposure.portfolioId().toString(), exposure, SNAPSHOT_TTL);
    }

    @Override
    public Optional<AegisDomainModels.RiskExposure> getExposure(UUID portfolioId) {
        return distributedStateCache.get(EXPOSURE_NAMESPACE, portfolioId.toString(), AegisDomainModels.RiskExposure.class)
                .or(() -> riskExposureRepository.findTopByPortfolioIdOrderByCalculatedAtDesc(portfolioId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(exposure -> {
                            distributedStateCache.put(EXPOSURE_NAMESPACE, portfolioId.toString(), exposure, SNAPSHOT_TTL);
                            return exposure;
                        }));
    }
}
