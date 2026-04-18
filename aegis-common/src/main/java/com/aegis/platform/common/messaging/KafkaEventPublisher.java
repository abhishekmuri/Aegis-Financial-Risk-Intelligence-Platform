package com.aegis.platform.common.messaging;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class KafkaEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(String topic, String key, Object payload, AegisEventContracts.EventMetadata metadata) {
        String correlationId = metadata != null && metadata.correlationId() != null && !metadata.correlationId().isBlank()
                ? metadata.correlationId()
                : fallbackCorrelationId();
        String idempotencyKey = metadata != null && metadata.idempotencyKey() != null && !metadata.idempotencyKey().isBlank()
                ? metadata.idempotencyKey()
                : UUID.randomUUID().toString();

        Message<?> message = MessageBuilder.withPayload(payload)
                .setHeader(KafkaHeaders.TOPIC, topic)
                .setHeader(KafkaHeaders.KEY, key)
                .setHeader(CorrelationHeaders.CORRELATION_ID, correlationId)
                .setHeader(CorrelationHeaders.IDEMPOTENCY_KEY, idempotencyKey)
                .build();

        kafkaTemplate.send(message);
    }

    private String fallbackCorrelationId() {
        String current = CorrelationIdHolder.get();
        return current != null && !current.isBlank() ? current : UUID.randomUUID().toString();
    }
}
