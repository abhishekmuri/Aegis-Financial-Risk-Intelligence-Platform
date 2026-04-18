package com.aegis.platform.common.messaging;

import org.apache.kafka.common.header.Headers;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

public final class CorrelationHeaders {

    public static final String CORRELATION_ID = "x-correlation-id";
    public static final String IDEMPOTENCY_KEY = "x-idempotency-key";

    private CorrelationHeaders() {
    }

    public static String getOrCreate(Headers headers, String key) {
        return Optional.ofNullable(headers.lastHeader(key))
                .map(header -> new String(header.value(), StandardCharsets.UTF_8))
                .filter(value -> !value.isBlank())
                .orElseGet(() -> {
                    String generated = UUID.randomUUID().toString();
                    headers.add(key, generated.getBytes(StandardCharsets.UTF_8));
                    return generated;
                });
    }
}
