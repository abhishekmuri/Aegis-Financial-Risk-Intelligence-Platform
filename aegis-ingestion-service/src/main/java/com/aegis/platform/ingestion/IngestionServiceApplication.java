package com.aegis.platform.ingestion;

import com.aegis.platform.common.domain.AegisDomainModels;
import com.aegis.platform.common.domain.AegisEnums;
import com.aegis.platform.common.domain.AegisValueObjects;
import com.aegis.platform.common.messaging.AegisEventContracts;
import com.aegis.platform.common.messaging.KafkaEventPublisher;
import com.aegis.platform.common.messaging.KafkaTopics;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.aegis.platform.common.security.AegisAuthorities;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@SpringBootApplication(scanBasePackages = "com.aegis.platform")
public class IngestionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IngestionServiceApplication.class, args);
    }
}

@RestController
@RequestMapping("/api/ingestion/transactions")
@Validated
class IngestionController {

    private final IngestionUseCase ingestionUseCase;

    IngestionController(IngestionUseCase ingestionUseCase) {
        this.ingestionUseCase = ingestionUseCase;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('" + AegisAuthorities.TXN_INGEST_WRITE + "')")
    AegisEventContracts.NormalizedTransactionEvent ingest(@Valid @RequestBody RawTransactionRequest request) {
        return ingestionUseCase.ingest(request);
    }
}

interface IngestionUseCase {
    AegisEventContracts.NormalizedTransactionEvent ingest(RawTransactionRequest request);
}

@Service
class DefaultIngestionService implements IngestionUseCase {

    private final KafkaEventPublisher eventPublisher;

    DefaultIngestionService(KafkaEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    @Override
    public AegisEventContracts.NormalizedTransactionEvent ingest(RawTransactionRequest request) {
        String correlationId = UUID.randomUUID().toString();
        String idempotencyKey = request.externalReference() + ":" + request.customerId() + ":" + request.accountId();
        Instant now = Instant.now();
        AegisEventContracts.EventMetadata metadata =
                new AegisEventContracts.EventMetadata(correlationId, idempotencyKey, now, "aegis-ingestion-service");

        AegisEventContracts.RawTransactionEvent rawEvent = new AegisEventContracts.RawTransactionEvent(
                metadata,
                request.transactionId(),
                request.customerId(),
                request.accountId(),
                request.merchantId(),
                request.amount(),
                request.currency(),
                request.transactionType(),
                request.channel()
        );

        AegisDomainModels.Transaction transaction = new AegisDomainModels.Transaction(
                request.transactionId(),
                request.externalReference(),
                request.customerId(),
                request.accountId(),
                request.merchantId(),
                new AegisValueObjects.Money(request.amount(), request.currency()),
                request.transactionType(),
                AegisEnums.TransactionStatus.NORMALIZED,
                request.occurredAt(),
                new AegisValueObjects.GeoLocation(request.country(), request.region(), request.city()),
                new AegisValueObjects.DeviceFingerprint(request.deviceId(), request.ipAddress(), request.channel()),
                correlationId
        );

        AegisEventContracts.NormalizedTransactionEvent normalizedEvent =
                new AegisEventContracts.NormalizedTransactionEvent(metadata, transaction);

        eventPublisher.publish(KafkaTopics.TXN_RAW, request.transactionId().toString(), rawEvent, metadata);
        eventPublisher.publish(KafkaTopics.TXN_NORMALIZED, request.transactionId().toString(), normalizedEvent, metadata);
        eventPublisher.publish(
                KafkaTopics.AUDIT_EVENTS,
                request.transactionId().toString(),
                new AegisEventContracts.AuditEvent(metadata, "TRANSACTION", request.transactionId(), "INGESTED", "Transaction received and normalized"),
                metadata
        );
        return normalizedEvent;
    }
}

record RawTransactionRequest(
        @NotNull UUID transactionId,
        @NotBlank String externalReference,
        @NotNull UUID customerId,
        @NotNull UUID accountId,
        @NotNull UUID merchantId,
        @NotNull BigDecimal amount,
        @NotBlank String currency,
        @NotNull AegisEnums.TransactionType transactionType,
        @NotBlank String channel,
        @NotBlank String country,
        String region,
        String city,
        @NotBlank String deviceId,
        @NotBlank String ipAddress,
        @NotNull Instant occurredAt
) {
}
