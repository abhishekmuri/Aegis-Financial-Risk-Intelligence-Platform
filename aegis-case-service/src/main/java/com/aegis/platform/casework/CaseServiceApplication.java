package com.aegis.platform.casework;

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
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;
import com.aegis.platform.common.security.AegisAuthorities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SpringBootApplication(
        scanBasePackages = "com.aegis.platform"
)
public class CaseServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CaseServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/cases")
class CaseController {

    private final CaseManagementUseCase caseManagementUseCase;

    CaseController(CaseManagementUseCase caseManagementUseCase) {
        this.caseManagementUseCase = caseManagementUseCase;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + AegisAuthorities.CASE_WRITE + "')")
    AegisDomainModels.CaseRecord open(@Valid @RequestBody CaseRequest request) {
        return caseManagementUseCase.open(request.alertId(), request.assignedTo(), request.notes());
    }

    @GetMapping("/{caseId}")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.CASE_READ + "')")
    AegisDomainModels.CaseRecord getCase(@PathVariable UUID caseId) {
        return caseManagementUseCase.getCase(caseId);
    }

    @PatchMapping("/{caseId}/assign")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.CASE_WRITE + "')")
    AegisDomainModels.CaseRecord assign(@PathVariable UUID caseId, @RequestBody AssignRequest request) {
        return caseManagementUseCase.assign(caseId, request.assignedTo());
    }

    @PatchMapping("/{caseId}/notes")
    @PreAuthorize("hasAuthority('" + AegisAuthorities.CASE_WRITE + "')")
    AegisDomainModels.CaseRecord updateNotes(@PathVariable UUID caseId, @RequestBody NotesRequest request) {
        return caseManagementUseCase.updateNotes(caseId, request.notes());
    }
}

interface CaseManagementUseCase {
    AegisDomainModels.CaseRecord open(UUID alertId, String assignedTo, String notes);

    AegisDomainModels.CaseRecord getCase(UUID caseId);

    AegisDomainModels.CaseRecord assign(UUID caseId, String assignedTo);

    AegisDomainModels.CaseRecord updateNotes(UUID caseId, String notes);
}

@Service
class DefaultCaseManagementService extends ReliableKafkaConsumerSupport<AegisEventContracts.AlertEvent>
        implements CaseManagementUseCase {

    private static final Logger logger = LoggerFactory.getLogger(DefaultCaseManagementService.class);

    private final KafkaEventPublisher eventPublisher;
    private final CaseStateStore caseStateStore;

    DefaultCaseManagementService(IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher) {
        this(idempotencyStore, eventPublisher, new InMemoryCaseStateStore());
    }

    @Autowired
    DefaultCaseManagementService(IdempotencyStore idempotencyStore, KafkaEventPublisher eventPublisher, CaseStateStore caseStateStore) {
        super(idempotencyStore);
        this.eventPublisher = eventPublisher;
        this.caseStateStore = caseStateStore;
    }

    @Override
    public AegisDomainModels.CaseRecord open(UUID alertId, String assignedTo, String notes) {
        AegisDomainModels.CaseRecord caseRecord = new AegisDomainModels.CaseRecord(
                UUID.randomUUID(),
                alertId,
                AegisEnums.CaseStatus.OPEN,
                assignedTo,
                notes,
                Instant.now()
        );
        caseStateStore.save(caseRecord);
        logger.info("Case opened: {} for alert {} assigned to {}", caseRecord.caseId(), alertId, assignedTo);
        return caseRecord;
    }

    @Override
    public AegisDomainModels.CaseRecord getCase(UUID caseId) {
        AegisDomainModels.CaseRecord caseRecord = caseStateStore.findById(caseId).orElse(null);
        if (caseRecord != null) {
            logger.debug("Case lookup cache hit for caseId {}", caseId);
            return caseRecord;
        }
        logger.warn("Case lookup cache miss for caseId {}", caseId);
        return new AegisDomainModels.CaseRecord(caseId, UUID.randomUUID(), AegisEnums.CaseStatus.CLOSED, 
                "system", "Case not found in store", Instant.now());
    }

    @Override
    public AegisDomainModels.CaseRecord assign(UUID caseId, String assignedTo) {
        AegisDomainModels.CaseRecord current = caseStateStore.findById(caseId).orElse(null);
        if (current == null) {
            logger.warn("Attempt to assign non-existent case {}", caseId);
            return new AegisDomainModels.CaseRecord(caseId, UUID.randomUUID(), AegisEnums.CaseStatus.CLOSED,
                    "system", "Case not found in store", Instant.now());
        }
        AegisDomainModels.CaseRecord updated = new AegisDomainModels.CaseRecord(
                current.caseId(),
                current.alertId(),
                current.status(),
                assignedTo,
                current.notes(),
                current.openedAt()
        );
        caseStateStore.save(updated);
        logger.info("Case {} reassigned to {}", caseId, assignedTo);
        return updated;
    }

    @Override
    public AegisDomainModels.CaseRecord updateNotes(UUID caseId, String notes) {
        AegisDomainModels.CaseRecord current = caseStateStore.findById(caseId).orElse(null);
        if (current == null) {
            logger.warn("Attempt to update notes for non-existent case {}", caseId);
            return new AegisDomainModels.CaseRecord(caseId, UUID.randomUUID(), AegisEnums.CaseStatus.CLOSED,
                    "system", "Case not found in store", Instant.now());
        }
        AegisDomainModels.CaseRecord updated = new AegisDomainModels.CaseRecord(
                current.caseId(),
                current.alertId(),
                current.status(),
                current.assignedTo(),
                notes,
                current.openedAt()
        );
        caseStateStore.save(updated);
        logger.info("Case {} notes updated", caseId);
        return updated;
    }

    @RetryableTopic
    @KafkaListener(topics = KafkaTopics.FRAUD_ALERTS, groupId = "aegis-case-service")
    void onAlert(ConsumerRecord<String, AegisEventContracts.AlertEvent> record) {
        process(record, (payload, correlationId, idempotencyKey) -> {
            if (payload.alert().severity() == AegisEnums.AlertSeverity.INFO) {
                return;
            }
            AegisDomainModels.CaseRecord caseRecord = open(payload.alert().alertId(), "queue:fraud-ops", "Auto-opened from fraud alert stream");
            AegisEventContracts.EventMetadata metadata =
                    new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, Instant.now(), "aegis-case-service");
            eventPublisher.publish(KafkaTopics.CASE_EVENTS, caseRecord.caseId().toString(),
                    new AegisEventContracts.CaseEvent(metadata, caseRecord), metadata);
            eventPublisher.publish(KafkaTopics.AUDIT_EVENTS, caseRecord.caseId().toString(),
                    new AegisEventContracts.AuditEvent(metadata, "CASE", caseRecord.caseId(), "OPENED", caseRecord.notes()), metadata);
        });
    }
}

record CaseRequest(@NotNull UUID alertId, @NotNull String assignedTo, @NotNull String notes) {
}

record AssignRequest(@NotNull String assignedTo) {
}

record NotesRequest(@NotNull String notes) {
}
