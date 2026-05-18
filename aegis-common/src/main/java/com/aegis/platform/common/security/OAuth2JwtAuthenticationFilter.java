package com.aegis.platform.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class OAuth2JwtAuthenticationFilter extends OncePerRequestFilter {

    private final AegisSecurityProperties securityProperties;
    private final JwtTokenService jwtTokenService;

    public OAuth2JwtAuthenticationFilter(AegisSecurityProperties securityProperties, JwtTokenService jwtTokenService) {
        this.securityProperties = securityProperties;
        this.jwtTokenService = jwtTokenService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !securityProperties.isEnabled()
                || !securityProperties.getOauth2().isEnabled()
                || isPublicPath(request.getRequestURI(), securityProperties.getPublicPaths());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if ((!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer "))
                && SecurityContextHolder.getContext().getAuthentication() != null
                && SecurityContextHolder.getContext().getAuthentication().isAuthenticated()) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "missing_bearer_token", "Bearer token is required");
            return;
        }

        try {
            AegisAuthenticatedPrincipal principal = jwtTokenService.authenticate(authorization.substring(7));
            if (!principal.hasAnyScope(securityProperties.getOauth2().getRequiredScopes())) {
                reject(response, HttpServletResponse.SC_FORBIDDEN, "insufficient_scope", "Required scope is missing");
                return;
            }
            request.setAttribute(AegisRequestSecurity.AUTHENTICATED_PRINCIPAL_ATTR, principal);
            SecurityContext securityContext = SecurityContextHolder.createEmptyContext();
            securityContext.setAuthentication(new UsernamePasswordAuthenticationToken(
                    principal,
                    "N/A",
                    authorities(principal)
            ));
            SecurityContextHolder.setContext(securityContext);
            filterChain.doFilter(request, response);
        } catch (JwtAuthenticationException ex) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "invalid_token", ex.getMessage());
        }
    }

    private List<SimpleGrantedAuthority> authorities(AegisAuthenticatedPrincipal principal) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        principal.scopes().forEach(scope -> authorities.add(new SimpleGrantedAuthority("SCOPE_" + scope)));
        principal.roles().forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
        principal.entitlements().forEach(entitlement -> authorities.add(new SimpleGrantedAuthority("ENTITLEMENT_" + entitlement)));
        return authorities;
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
