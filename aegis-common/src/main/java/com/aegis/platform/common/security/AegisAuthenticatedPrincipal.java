package com.aegis.platform.common.security;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

public record AegisAuthenticatedPrincipal(
        String subject,
        Set<String> scopes,
        Set<String> roles,
        Instant expiresAt,
        String tokenId
) {

    public boolean hasAnyScope(Collection<String> requiredScopes) {
        return requiredScopes == null || requiredScopes.isEmpty() || requiredScopes.stream().anyMatch(scopes::contains);
    }
}
