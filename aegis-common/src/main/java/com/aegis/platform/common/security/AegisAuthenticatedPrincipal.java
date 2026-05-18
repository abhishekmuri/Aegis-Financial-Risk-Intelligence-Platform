package com.aegis.platform.common.security;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

public record AegisAuthenticatedPrincipal(
        String subject,
        Set<String> scopes,
        Set<String> roles,
        Set<String> entitlements,
        Instant expiresAt,
        String tokenId
) {

    public boolean hasAnyScope(Collection<String> requiredScopes) {
        return requiredScopes == null || requiredScopes.isEmpty() || requiredScopes.stream().anyMatch(scopes::contains);
    }

    public boolean hasAnyRole(Collection<String> requiredRoles) {
        return requiredRoles == null || requiredRoles.isEmpty() || requiredRoles.stream()
                .map(AegisRoleEntitlements::normalizeRole)
                .anyMatch(roles::contains);
    }

    public boolean hasAnyEntitlement(Collection<String> requiredEntitlements) {
        return requiredEntitlements == null || requiredEntitlements.isEmpty() || requiredEntitlements.stream()
                .map(AegisRoleEntitlements::normalizeEntitlement)
                .anyMatch(entitlements::contains);
    }
}
