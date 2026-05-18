package com.aegis.platform.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import java.io.IOException;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class MutualTlsAuthenticationFilter extends OncePerRequestFilter {

    private final AegisSecurityProperties securityProperties;

    public MutualTlsAuthenticationFilter(AegisSecurityProperties securityProperties) {
        this.securityProperties = securityProperties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !securityProperties.isEnabled()
                || !securityProperties.getMtls().isEnabled()
                || isPublicPath(request.getRequestURI(), securityProperties.getPublicPaths());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        X509Certificate[] chain = (X509Certificate[]) request.getAttribute("jakarta.servlet.request.X509Certificate");
        if ((chain == null || chain.length == 0) && securityProperties.getMtls().isRequired()) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "client_certificate_required", "Mutual TLS client certificate is required");
            return;
        }
        if (chain == null || chain.length == 0) {
            filterChain.doFilter(request, response);
            return;
        }

        X509Certificate certificate = chain[0];
        try {
            certificate.checkValidity();
            String commonName = commonName(certificate);
            if (!matchesAllowedPrefix(commonName, securityProperties.getMtls().getAllowedSubjectCnPrefixes())) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "invalid_client_certificate", "Certificate subject is not allowed");
                return;
            }
            if (!matchesAllowedIssuer(certificate.getIssuerX500Principal().getName(), securityProperties.getMtls().getAllowedIssuers())) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "invalid_client_certificate", "Certificate issuer is not allowed");
                return;
            }
            AegisMutualTlsPrincipal principal = new AegisMutualTlsPrincipal(
                    certificate.getSubjectX500Principal().getName(),
                    certificate.getIssuerX500Principal().getName(),
                    commonName,
                    certificate.getSerialNumber().toString(16),
                    Instant.ofEpochMilli(certificate.getNotAfter().getTime())
            );
            request.setAttribute(AegisRequestSecurity.MTLS_PRINCIPAL_ATTR, principal);
            SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
            securityContext.setAuthentication(new PreAuthenticatedAuthenticationToken(
                    principal,
                    principal.serialNumber(),
                    authorities(principal)
            ));
            SecurityContextHolder.setContext(securityContext);
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "invalid_client_certificate", ex.getMessage());
        }
    }

    private List<SimpleGrantedAuthority> authorities(AegisMutualTlsPrincipal principal) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_MTLS_CLIENT"));
        authorities.add(new SimpleGrantedAuthority(AegisAuthorities.ROLE_PLATFORM_SERVICE));
        AegisRoleEntitlements.entitlementsForRoles(Set.of(AegisRoles.PLATFORM_SERVICE))
                .forEach(entitlement -> authorities.add(new SimpleGrantedAuthority("ENTITLEMENT_" + entitlement)));
        authorities.add(new SimpleGrantedAuthority("CN_" + principal.commonName()));
        return authorities;
    }

    private String commonName(X509Certificate certificate) throws Exception {
        LdapName name = new LdapName(certificate.getSubjectX500Principal().getName());
        for (Rdn rdn : name.getRdns()) {
            if ("CN".equalsIgnoreCase(rdn.getType())) {
                return String.valueOf(rdn.getValue());
            }
        }
        return certificate.getSubjectX500Principal().getName();
    }

    private boolean matchesAllowedPrefix(String commonName, List<String> prefixes) {
        return prefixes == null || prefixes.isEmpty() || prefixes.stream()
                .filter(StringUtils::hasText)
                .anyMatch(commonName::startsWith);
    }

    private boolean matchesAllowedIssuer(String issuer, List<String> allowedIssuers) {
        return allowedIssuers == null || allowedIssuers.isEmpty() || allowedIssuers.stream()
                .filter(StringUtils::hasText)
                .anyMatch(issuer::contains);
    }

    private boolean isPublicPath(String requestUri, List<String> publicPaths) {
        return publicPaths.stream().anyMatch(path -> requestUri.equals(path) || requestUri.startsWith(path + "/"));
    }

    private void reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
