package com.aegis.platform.common.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public abstract class ReliableKafkaConsumerSupport<T> {

    private static final Logger log = LoggerFactory.getLogger(ReliableKafkaConsumerSupport.class);

    private final IdempotencyStore idempotencyStore;

    protected ReliableKafkaConsumerSupport(IdempotencyStore idempotencyStore) {
        this.idempotencyStore = idempotencyStore;
    }

    public void process(ConsumerRecord<String, T> record, MessageHandler<T> handler) {
        String correlationId = CorrelationHeaders.getOrCreate(record.headers(), CorrelationHeaders.CORRELATION_ID);
        String idempotencyKey = CorrelationHeaders.getOrCreate(record.headers(), CorrelationHeaders.IDEMPOTENCY_KEY);

        if (!idempotencyStore.markIfNew(idempotencyKey)) {
            log.info("Skipping duplicate event for correlationId={} idempotencyKey={}", correlationId, idempotencyKey);
            return;
        }

        CorrelationIdHolder.set(correlationId);
        try {
            handler.handle(record.value(), correlationId, idempotencyKey);
        } finally {
            CorrelationIdHolder.clear();
        }
    }

    @FunctionalInterface
    public interface MessageHandler<T> {
        void handle(T payload, String correlationId, String idempotencyKey);
    }
}
