package com.aegis.platform.gateway;

import com.aegis.platform.common.security.AegisAuthenticatedPrincipal;
import com.aegis.platform.common.security.AegisMutualTlsPrincipal;
import com.aegis.platform.common.security.AegisRequestSecurity;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
class ApiRateLimitingFilter extends OncePerRequestFilter {

    private final GatewayRateLimitProperties properties;
    private final Map<String, TokenBucket> buckets = new ConcurrentHashMap<>();

    ApiRateLimitingFilter(GatewayRateLimitProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.isEnabled() || isExemptPath(request.getRequestURI(), properties.getExemptPaths());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String principalKey = principalKey(request);
        boolean anonymous = principalKey.startsWith("ip:");
        long capacity = anonymous ? properties.getAnonymousCapacity() : properties.getCapacity();
        TokenBucket bucket = buckets.computeIfAbsent(principalKey,
                key -> new TokenBucket(capacity, properties.getRefillTokens(), properties.getRefillPeriod()));
        TokenConsumption consumption = bucket.tryConsume();
        response.setHeader("X-RateLimit-Limit", String.valueOf(capacity));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(consumption.remainingTokens()));
        if (!consumption.allowed()) {
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(consumption.retryAfterSeconds()));
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"rate_limit_exceeded\",\"message\":\"API rate limit exceeded\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private String principalKey(HttpServletRequest request) {
        return AegisRequestSecurity.authenticatedPrincipal(request)
                .map(AegisAuthenticatedPrincipal::subject)
                .filter(StringUtils::hasText)
                .map(subject -> "sub:" + subject)
                .or(() -> AegisRequestSecurity.mtlsPrincipal(request)
                        .map(AegisMutualTlsPrincipal::commonName)
                        .filter(StringUtils::hasText)
                        .map(subject -> "mtls:" + subject))
                .orElse("ip:" + clientIp(request));
    }

    private String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private boolean isExemptPath(String requestUri, List<String> exemptPaths) {
        return exemptPaths.stream().anyMatch(path -> requestUri.equals(path) || requestUri.startsWith(path + "/"));
    }

    private static final class TokenBucket {
        private final long capacity;
        private final long refillTokens;
        private final Duration refillPeriod;
        private long availableTokens;
        private Instant lastRefill;

        private TokenBucket(long capacity, long refillTokens, Duration refillPeriod) {
            this.capacity = capacity;
            this.refillTokens = Math.max(1, refillTokens);
            this.refillPeriod = refillPeriod;
            this.availableTokens = capacity;
            this.lastRefill = Instant.now();
        }

        private synchronized TokenConsumption tryConsume() {
            refillIfNeeded();
            if (availableTokens > 0) {
                availableTokens--;
                return new TokenConsumption(true, availableTokens, 0);
            }
            long retryAfter = Math.max(1, refillPeriod.minusMillis(Duration.between(lastRefill, Instant.now()).toMillis()).toSeconds());
            return new TokenConsumption(false, availableTokens, retryAfter);
        }

        private void refillIfNeeded() {
            Duration elapsed = Duration.between(lastRefill, Instant.now());
            if (elapsed.compareTo(refillPeriod) < 0) {
                return;
            }
            long intervals = Math.max(1, elapsed.toMillis() / refillPeriod.toMillis());
            long replenished = intervals * refillTokens;
            availableTokens = Math.min(capacity, availableTokens + replenished);
            lastRefill = lastRefill.plusMillis(intervals * refillPeriod.toMillis());
        }
    }

    private record TokenConsumption(boolean allowed, long remainingTokens, long retryAfterSeconds) {
    }
}
