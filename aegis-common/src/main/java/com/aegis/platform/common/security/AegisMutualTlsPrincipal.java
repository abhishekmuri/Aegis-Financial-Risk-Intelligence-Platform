package com.aegis.platform.common.security;

import java.time.Instant;

public record AegisMutualTlsPrincipal(
        String subjectDn,
        String issuerDn,
        String commonName,
        String serialNumber,
        Instant notAfter
) {
}
