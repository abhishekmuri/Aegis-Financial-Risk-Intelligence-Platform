package com.aegis.platform.common.messaging;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class InMemoryIdempotencyStore implements IdempotencyStore {

    private final Set<String> seenKeys = ConcurrentHashMap.newKeySet();

    @Override
    public boolean markIfNew(String idempotencyKey) {
        return seenKeys.add(idempotencyKey);
    }
}
