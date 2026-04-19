package com.aegis.platform.casework;

import com.aegis.platform.common.adapters.out.persistence.AegisPersistenceMapper;
import com.aegis.platform.common.cache.DistributedStateCache;
import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.persistence.CaseRecordJpaRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

interface CaseStateStore {

    AegisDomainModels.CaseRecord save(AegisDomainModels.CaseRecord caseRecord);

    Optional<AegisDomainModels.CaseRecord> findById(UUID caseId);
}

final class InMemoryCaseStateStore implements CaseStateStore {

    private final Map<UUID, AegisDomainModels.CaseRecord> cases = new ConcurrentHashMap<>();

    @Override
    public AegisDomainModels.CaseRecord save(AegisDomainModels.CaseRecord caseRecord) {
        cases.put(caseRecord.caseId(), caseRecord);
        return caseRecord;
    }

    @Override
    public Optional<AegisDomainModels.CaseRecord> findById(UUID caseId) {
        return Optional.ofNullable(cases.get(caseId));
    }
}

@Component
@ConditionalOnProperty(prefix = "aegis.persistence", name = "enabled", havingValue = "true")
final class PersistentCaseStateStore implements CaseStateStore {

    private static final String CASE_NAMESPACE = "case";

    private final CaseRecordJpaRepository caseRecordRepository;
    private final DistributedStateCache distributedStateCache;

    PersistentCaseStateStore(CaseRecordJpaRepository caseRecordRepository, DistributedStateCache distributedStateCache) {
        this.caseRecordRepository = caseRecordRepository;
        this.distributedStateCache = distributedStateCache;
    }

    @Override
    public AegisDomainModels.CaseRecord save(AegisDomainModels.CaseRecord caseRecord) {
        caseRecordRepository.save(AegisPersistenceMapper.toEntity(caseRecord));
        distributedStateCache.put(CASE_NAMESPACE, caseRecord.caseId().toString(), caseRecord, Duration.ofDays(90));
        return caseRecord;
    }

    @Override
    public Optional<AegisDomainModels.CaseRecord> findById(UUID caseId) {
        return distributedStateCache.get(CASE_NAMESPACE, caseId.toString(), AegisDomainModels.CaseRecord.class)
                .or(() -> caseRecordRepository.findById(caseId)
                        .map(AegisPersistenceMapper::toDomain)
                        .map(caseRecord -> {
                            distributedStateCache.put(CASE_NAMESPACE, caseId.toString(), caseRecord, Duration.ofDays(90));
                            return caseRecord;
                        }));
    }
}
