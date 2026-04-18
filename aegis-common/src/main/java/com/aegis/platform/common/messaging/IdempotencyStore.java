package com.aegis.platform.common.messaging;

public interface IdempotencyStore {

    boolean markIfNew(String idempotencyKey);
}
