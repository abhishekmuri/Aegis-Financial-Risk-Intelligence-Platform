package com.aegis.platform.common.secrets;

import java.util.Optional;

public interface SecretResolver {

    Optional<String> resolve(String reference);

    default String resolveRequired(String reference) {
        return resolve(reference).orElseThrow(() -> new IllegalStateException("Secret not found for reference: " + reference));
    }
}
