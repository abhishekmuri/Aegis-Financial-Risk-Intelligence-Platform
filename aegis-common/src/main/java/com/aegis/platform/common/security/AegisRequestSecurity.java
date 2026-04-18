package com.aegis.platform.common.security;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

public final class AegisRequestSecurity {

    public static final String AUTHENTICATED_PRINCIPAL_ATTR = "com.aegis.platform.security.authenticatedPrincipal";
    public static final String MTLS_PRINCIPAL_ATTR = "com.aegis.platform.security.mtlsPrincipal";

    private AegisRequestSecurity() {
    }

    public static Optional<AegisAuthenticatedPrincipal> authenticatedPrincipal(HttpServletRequest request) {
        Object candidate = request.getAttribute(AUTHENTICATED_PRINCIPAL_ATTR);
        return candidate instanceof AegisAuthenticatedPrincipal principal ? Optional.of(principal) : Optional.empty();
    }

    public static Optional<AegisMutualTlsPrincipal> mtlsPrincipal(HttpServletRequest request) {
        Object candidate = request.getAttribute(MTLS_PRINCIPAL_ATTR);
        return candidate instanceof AegisMutualTlsPrincipal principal ? Optional.of(principal) : Optional.empty();
    }
}
