package com.aegis.platform.alert;

import com.aegis.platform.common.adapters.out.persistence.AegisPersistenceMapper;
import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.persistence.AlertJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

interface AlertStateStore {

    AegisDomainModels.Alert save(AegisDomainModels.Alert alert);

    Optional<AegisDomainModels.Alert> findById(UUID alertId);
}

final class InMemoryAlertStateStore implements AlertStateStore {

    private final Map<UUID, AegisDomainModels.Alert> alerts = new ConcurrentHashMap<>();

    @Override
    public AegisDomainModels.Alert save(AegisDomainModels.Alert alert) {
        alerts.put(alert.alertId(), alert);
        return alert;
    }

    @Override
    public Optional<AegisDomainModels.Alert> findById(UUID alertId) {
        return Optional.ofNullable(alerts.get(alertId));
    }
}

@Component
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
final class PersistentAlertStateStore implements AlertStateStore {

    private static final String ALERT_NAMESPACE = "alert";

    private final AlertJpaRepository alertRepository;
    private final DistributedStateCache distributedStateCache;

    PersistentAlertStateStore(AlertJpaRepository alertRepository, DistributedStateCache distributedStateCache) {
        this.alertRepository = alertRepository;
        this.distributedStateCache = distributedStateCache;
    }

    @Override
    public AegisDomainModels.Alert save(AegisDomainModels.Alert alert) {
        alertRepository.save(AegisPersistenceMapper.toEntity(alert));
        distributedStateCache.put(ALERT_NAMESPACE, alert.alertId().toString(), alert, Duration.ofDays(30));
        return alert;
    }

    @Override
    public Optional<AegisDomainModels.Alert> findById(UUID alertId) {
        return distributedStateCache.get(ALERT_NAMESPACE, alertId.toString(), AegisDomainModels.Alert.class)
                .or(() -> alertRepository.findById(alertId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(alert -> {
                            distributedStateCache.put(ALERT_NAMESPACE, alertId.toString(), alert, Duration.ofDays(30));
                            return alert;
                        }));
    }
}
