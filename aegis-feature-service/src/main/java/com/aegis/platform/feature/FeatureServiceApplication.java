package com.aegis.platform.feature;

import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.domain.AegisValueObjects;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.IdempotencyStore;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import com.aegis.platform.common.messaging.ReliableKafkaConsumerSupport;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.aegis.platform.common.security.AegisAuthorities;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform",
        exclude = {
                DataSourceAutoConfiguration.class,
                HibernateJpaAutoConfiguration.class
        }
)
public class FeatureServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FeatureServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/features")
class FeatureController {

    private final FeatureEngineeringUseCase featureEngineeringUseCase;

    FeatureController(FeatureEngineeringUseCase featureEngineeringUseCase) {
        this.featureEngineeringUseCase = featureEngineeringUseCase;
    }

    @GetMapping("/transactions/{transactionId}")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.FEATURE_READ + "')")
    Map<String, Double> buildFeatures(@PathVariable UUID transactionId) {
        return featureEngineeringUseCase.buildFeatures(new AegisDomainModels.Transaction(
                transactionId,
                "manual-preview",
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new AegisValueObjects.Money(BigDecimal.valueOf(1250), "USD"),
                AegisEnums.TransactionType.PURCHASE,
                AegisEnums.TransactionStatus.NORMALIZED,
                Instant.now(),
                new AegisValueObjects.GeoLocation("US", "NY", "New York"),
                new AegisValueObjects.DeviceFingerprint("preview-device", "127.0.0.1", "CARD_NOT_PRESENT"),
                "preview-correlation"
        ));
    }
}

interface FeatureEngineeringUseCase {
    Map<String, Double> buildFeatures(AegisDomainModels.Transaction transaction);
}

@Service
class DefaultFeatureEngineeringService extends ReliableKafkaConsumerSupport<AegisEventContracts.NormalizedTransactionEvent>
        implements FeatureEngineeringUseCase {

    private final IdempotencyStore idempotencyStore;
    private final KafkaEventPublisher eventPublisher;
    private final EntityStore entityStore;

    DefaultFeatureEngineeringService(IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher, EntityStore entityStore) {
        super(idempotencyStore);
        this.idempotencyStore = idempotencyStore;
        this.eventPublisher = eventPublisher;
        this.entityStore = entityStore;
    }

    @Override
    public Map<String, Double> buildFeatures(AegisDomainModels.Transaction transaction) {
        double amount = transaction.amount().amount().doubleValue();
        return Map.of(
                "amount_zscore", Math.min(1.0d, amount / 10_000d),
                "high_risk_channel", "CARD_NOT_PRESENT".equalsIgnoreCase(transaction.deviceFingerprint().channel()) ? 1d : 0d,
                "geo_velocity", "US".equalsIgnoreCase(transaction.location().country()) ? 0.15d : 0.8d,
                "account_velocity", Math.min(1.0d, (transaction.accountId().hashCode() & 255) / 255.0d),
                "merchant_heat", Math.min(1.0d, (transaction.merchantId().hashCode() & 255) / 255.0d)
        );
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.TXN_NORMALIZED, groupId = "aegis-feature-service")
    void onNormalizedTransaction(ConsumerRecord<String, AegisEventContracts.NormalizedTransactionEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            Map<String, Double> features = new HashMap<>(buildFeatures(payload.transaction()));

            AegisDomainModels.CustomerProfile customerProfile = entityStore.getOrCreateCustomer(
                    payload.transaction().customerId(),
                    features.get("account_velocity")
            );
            AegisDomainModels.MerchantProfile merchantProfile = entityStore.getOrCreateMerchant(
                    payload.transaction().merchantId(),
                    features.get("merchant_heat")
            );
            features.put("watchlist_hit", customerProfile.watchlistFlags().isEmpty() ? 0d : 1d);
            features.put("merchant_risk", merchantProfile.highRisk() ? 1d : riskSignal(merchantProfile.riskLevel()));
            features.put("device_reputation", entityStore.deviceRiskScore(payload.transaction().customerId()));

            AegisEventContracts.EventMetadata metadata =
                    new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-feature-service");

            eventPublisher.publish(
                    KafkaTopics.TXN_ENRICHED,
                    payload.transaction().transactionId().toString(),
                    new AegisEventContracts.EnrichedTransactionEvent(metadata, payload.transaction(), customerProfile, merchantProfile, features),
                    metadata
            );
            eventPublisher.publish(
                    KafkaTopics.FRAUD_FEATURES,
                    payload.transaction().transactionId().toString(),
                    new AegisEventContracts.FraudFeaturesEvent(
                            metadata,
                            payload.transaction().transactionId(),
                            payload.transaction().customerId(),
                            payload.transaction().accountId(),
                            payload.transaction().merchantId(),
                            features
                    ),
                    metadata
            );
            eventPublisher.publish(
                    KafkaTopics.FRAUD_SCORE_REQUEST,
                    payload.transaction().transactionId().toString(),
                    new AegisEventContracts.FraudScoreRequestEvent(
                            metadata,
                            payload.transaction(),
                            customerProfile,
                            merchantProfile,
                            features,
                            AegisEnums.ScoringMode.ENSEMBLE
                    ),
                    metadata
            );
        });
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.CUSTOMER_EVENTS, groupId = "aegis-feature-service-customer")
    void onCustomerEvent(ConsumerRecord<String, AegisEventContracts.CustomerEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.CustomerEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                entityStore.updateCustomer(payload.customerId(), payload));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.MERCHANT_EVENTS, groupId = "aegis-feature-service-merchant")
    void onMerchantEvent(ConsumerRecord<String, AegisEventContracts.MerchantEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.MerchantEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                entityStore.updateMerchant(payload.merchantId(), payload));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.WATCHLIST_EVENTS, groupId = "aegis-feature-service-watchlist")
    void onWatchlistEvent(ConsumerRecord<String, AegisEventContracts.WatchlistEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.WatchlistEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                entityStore.updateWatchlist(payload.customerId(), payload));
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.DEVICE_EVENTS, groupId = "aegis-feature-service-device")
    void onDeviceEvent(ConsumerRecord<String, AegisEventContracts.DeviceEvent> record) {
        new ReliableKafkaConsumerSupport<AegisEventContracts.DeviceEvent>(idempotencyStore) {
        }.process(record, (payload, correlationId, idempotencyKey) ->
                entityStore.updateDevice(payload.customerId(), payload));
    }

    private double riskSignal(AegisEnums.RiskLevel riskLevel) {
        return switch (riskLevel) {
            case LOW -> 0.15d;
            case MEDIUM -> 0.45d;
            case HIGH -> 0.80d;
            case CRITICAL -> 1.0d;
        };
    }
}

@Component
class EntityStore {
    private static final String CUSTOMER_NAMESPACE = "feature-customer";
    private static final String MERCHANT_NAMESPACE = "feature-merchant";
    private static final String WATCHLIST_NAMESPACE = "feature-watchlist";
    private static final String DEVICE_NAMESPACE = "feature-device";

    private final DistributedStateCache distributedStateCache;
    private final Map<UUID, AegisDomainModels.CustomerProfile> customers = new ConcurrentHashMap<>();
    private final Map<UUID, AegisDomainModels.MerchantProfile> merchants = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> watchlists = new ConcurrentHashMap<>();
    private final Map<UUID, Double> deviceRiskScores = new ConcurrentHashMap<>();

    EntityStore() {
        this(null);
    }

    @Autowired
    EntityStore(DistributedStateCache distributedStateCache) {
        this.distributedStateCache = distributedStateCache;
    }

    public AegisDomainModels.CustomerProfile getOrCreateCustomer(UUID customerId, Double riskScore) {
        AegisDomainModels.CustomerProfile cachedCustomer = customers.get(customerId);
        if (cachedCustomer == null && distributedStateCache != null) {
            cachedCustomer = distributedStateCache.get(CUSTOMER_NAMESPACE, customerId.toString(), AegisDomainModels.CustomerProfile.class).orElse(null);
            if (cachedCustomer != null) {
                customers.put(customerId, cachedCustomer);
            }
        }
        AegisDomainModels.CustomerProfile profile = customers.compute(customerId, (id, current) -> {
            Set<String> watchlistFlags = currentWatchlistFlags(id);
            AegisEnums.RiskLevel baseRisk = current == null
                    ? AegisEnums.RiskLevel.MEDIUM
                    : current.riskLevel();
            AegisEnums.RiskLevel derivedRisk = deriveCustomerRisk(baseRisk, riskScore, watchlistFlags, deviceRiskScore(id));
            return new AegisDomainModels.CustomerProfile(
                    id,
                    current == null ? "Customer-" + id : current.fullName(),
                    current == null ? "STANDARD" : current.segment(),
                    derivedRisk,
                    current == null ? BigDecimal.valueOf(0.75) : current.kycScore(),
                    watchlistFlags,
                    current == null ? Instant.now().minusSeconds(86400L * 365) : current.onboardedAt()
            );
        });
        cache(CUSTOMER_NAMESPACE, customerId.toString(), profile);
        return profile;
    }

    public AegisDomainModels.MerchantProfile getOrCreateMerchant(UUID merchantId, Double riskScore) {
        AegisDomainModels.MerchantProfile cachedMerchant = merchants.get(merchantId);
        if (cachedMerchant == null && distributedStateCache != null) {
            cachedMerchant = distributedStateCache.get(MERCHANT_NAMESPACE, merchantId.toString(), AegisDomainModels.MerchantProfile.class).orElse(null);
            if (cachedMerchant != null) {
                merchants.put(merchantId, cachedMerchant);
            }
        }
        AegisDomainModels.MerchantProfile profile = merchants.compute(merchantId, (id, current) -> {
            AegisEnums.RiskLevel riskLevel = current == null
                    ? (riskScore != null && riskScore > 0.7 ? AegisEnums.RiskLevel.HIGH : AegisEnums.RiskLevel.MEDIUM)
                    : current.riskLevel();
            return new AegisDomainModels.MerchantProfile(
                    id,
                    current == null ? "Merchant-" + id : current.name(),
                    current == null ? "5411" : current.categoryCode(),
                    riskLevel,
                    current == null ? new AegisValueObjects.GeoLocation("US", "NY", "New York") : current.location(),
                    current == null ? BigDecimal.valueOf(0.02) : current.chargebackRate(),
                    riskLevel == AegisEnums.RiskLevel.HIGH || riskLevel == AegisEnums.RiskLevel.CRITICAL
            );
        });
        cache(MERCHANT_NAMESPACE, merchantId.toString(), profile);
        return profile;
    }

    public void updateCustomer(UUID customerId, AegisEventContracts.CustomerEvent event) {
        AegisDomainModels.CustomerProfile profile = new AegisDomainModels.CustomerProfile(
                event.customerId(),
                event.fullName(),
                "STANDARD",
                deriveCustomerRisk(event.riskLevel(), null, currentWatchlistFlags(customerId), deviceRiskScore(customerId)),
                BigDecimal.valueOf(0.75),
                currentWatchlistFlags(customerId),
                Instant.now()
        );
        customers.put(customerId, profile);
        cache(CUSTOMER_NAMESPACE, customerId.toString(), profile);
    }

    public void updateMerchant(UUID merchantId, AegisEventContracts.MerchantEvent event) {
        AegisDomainModels.MerchantProfile profile = new AegisDomainModels.MerchantProfile(
                event.merchantId(),
                event.name(),
                "5411",
                event.riskLevel(),
                new AegisValueObjects.GeoLocation("US", "NY", "New York"),
                BigDecimal.valueOf(0.02),
                event.riskLevel() == AegisEnums.RiskLevel.HIGH
        );
        merchants.put(merchantId, profile);
        cache(MERCHANT_NAMESPACE, merchantId.toString(), profile);
    }

    public void updateWatchlist(UUID customerId, AegisEventContracts.WatchlistEvent event) {
        watchlists.compute(customerId, (id, current) -> {
            Set<String> updated = current == null ? new HashSet<>() : new HashSet<>(current);
            if (event.active()) {
                updated.add(event.watchlistCode());
            } else {
                updated.remove(event.watchlistCode());
            }
            return updated;
        });
        cache(WATCHLIST_NAMESPACE, customerId.toString(), currentWatchlistFlags(customerId));
        customers.computeIfPresent(customerId, (id, current) -> new AegisDomainModels.CustomerProfile(
                current.customerId(),
                current.fullName(),
                current.segment(),
                deriveCustomerRisk(current.riskLevel(), null, currentWatchlistFlags(customerId), deviceRiskScore(customerId)),
                current.kycScore(),
                currentWatchlistFlags(customerId),
                current.onboardedAt()
        ));
    }

    public void updateDevice(UUID customerId, AegisEventContracts.DeviceEvent event) {
        double deviceRisk = computeDeviceRisk(event);
        deviceRiskScores.put(customerId, deviceRisk);
        cache(DEVICE_NAMESPACE, customerId.toString(), deviceRisk);
        customers.computeIfPresent(customerId, (id, current) -> new AegisDomainModels.CustomerProfile(
                current.customerId(),
                current.fullName(),
                current.segment(),
                deriveCustomerRisk(current.riskLevel(), null, currentWatchlistFlags(customerId), deviceRiskScore(customerId)),
                current.kycScore(),
                current.watchlistFlags(),
                current.onboardedAt()
        ));
    }

    public double deviceRiskScore(UUID customerId) {
        Double cached = deviceRiskScores.get(customerId);
        if (cached == null && distributedStateCache != null) {
            cached = distributedStateCache.get(DEVICE_NAMESPACE, customerId.toString(), Double.class).orElse(null);
            if (cached != null) {
                deviceRiskScores.put(customerId, cached);
            }
        }
        return cached != null ? cached : 0.15d;
    }

    private Set<String> currentWatchlistFlags(UUID customerId) {
        Set<String> existing = watchlists.get(customerId);
        if (existing == null && distributedStateCache != null) {
            existing = readWatchlist(customerId);
            watchlists.put(customerId, existing);
        }
        return Set.copyOf(existing == null ? Set.of() : existing);
    }

    private AegisEnums.RiskLevel deriveCustomerRisk(
            AegisEnums.RiskLevel baseRisk,
            Double transactionSignal,
            Set<String> watchlistFlags,
            double deviceRisk
    ) {
        if (!watchlistFlags.isEmpty() || deviceRisk >= 0.85d) {
            return AegisEnums.RiskLevel.HIGH;
        }
        if (transactionSignal != null && transactionSignal >= 0.70d) {
            return AegisEnums.RiskLevel.HIGH;
        }
        return baseRisk;
    }

    private double computeDeviceRisk(AegisEventContracts.DeviceEvent event) {
        double risk = "CARD_NOT_PRESENT".equalsIgnoreCase(event.channel()) ? 0.90d : 0.35d;
        if (event.ipAddress() != null && !event.ipAddress().startsWith("10.") && !event.ipAddress().startsWith("192.168")) {
            risk = Math.min(1.0d, risk + 0.10d);
        }
        return risk;
    }

    private void cache(String namespace, String key, Object value) {
        if (distributedStateCache != null) {
            distributedStateCache.put(namespace, key, value);
        }
    }

    @SuppressWarnings("unchecked")
    private Set<String> readWatchlist(UUID customerId) {
        return distributedStateCache.get(WATCHLIST_NAMESPACE, customerId.toString(), Set.class)
                .map(flags -> (Set<String>) flags)
                .orElse(Set.of());
    }
}
