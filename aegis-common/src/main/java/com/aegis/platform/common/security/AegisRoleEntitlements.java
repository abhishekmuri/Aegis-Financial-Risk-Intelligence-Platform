package com.aegis.platform.common.security;

import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AegisRoleEntitlements {

    private static final Set<String> ALL_ENTITLEMENTS = Set.of(
            AegisEntitlements.GATEWAY_READ,
            AegisEntitlements.TXN_INGEST_WRITE,
            AegisEntitlements.FEATURE_READ,
            AegisEntitlements.FRAUD_SCORE_EXECUTE,
            AegisEntitlements.DECISION_EVALUATE,
            AegisEntitlements.DECISION_READ,
            AegisEntitlements.RISK_WRITE,
            AegisEntitlements.RISK_READ,
            AegisEntitlements.STRESS_EXECUTE,
            AegisEntitlements.STRESS_READ,
            AegisEntitlements.ALERT_WRITE,
            AegisEntitlements.ALERT_READ,
            AegisEntitlements.CASE_WRITE,
            AegisEntitlements.CASE_READ,
            AegisEntitlements.MODEL_READ,
            AegisEntitlements.MODEL_DEPLOY
    );

    private static final Map<String, Set<String>> ROLE_ENTITLEMENTS = defaultMappings();

    private AegisRoleEntitlements() {
    }

    public static Set<String> entitlementsForRoles(Collection<String> roles) {
        Set<String> entitlements = new LinkedHashSet<>();
        if (roles == null) {
            return entitlements;
        }
        roles.stream()
                .map(AegisRoleEntitlements::normalizeRole)
                .map(ROLE_ENTITLEMENTS::get)
                .filter(set -> set != null && !set.isEmpty())
                .forEach(entitlements::addAll);
        return Set.copyOf(entitlements);
    }

    public static Set<String> normalizeRoles(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        roles.stream()
                .map(AegisRoleEntitlements::normalizeRole)
                .filter(StringUtils::hasText)
                .forEach(normalized::add);
        return Set.copyOf(normalized);
    }

    public static Set<String> normalizeEntitlements(Collection<String> entitlements) {
        if (entitlements == null || entitlements.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        entitlements.stream()
                .map(AegisRoleEntitlements::normalizeEntitlement)
                .filter(StringUtils::hasText)
                .forEach(normalized::add);
        return Set.copyOf(normalized);
    }

    public static String normalizeRole(String rawRole) {
        if (!StringUtils.hasText(rawRole)) {
            return null;
        }
        String normalized = rawRole.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring("ROLE_".length());
        }
        return normalized.replaceAll("[^A-Z0-9]+", "_");
    }

    public static String normalizeEntitlement(String rawEntitlement) {
        if (!StringUtils.hasText(rawEntitlement)) {
            return null;
        }
        String normalized = rawEntitlement.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ENTITLEMENT_")) {
            normalized = normalized.substring("ENTITLEMENT_".length());
        }
        return normalized.replaceAll("[^A-Z0-9]+", "_");
    }

    private static Map<String, Set<String>> defaultMappings() {
        Map<String, Set<String>> mappings = new LinkedHashMap<>();
        mappings.put(AegisRoles.PLATFORM_ADMIN, ALL_ENTITLEMENTS);
        mappings.put(AegisRoles.PLATFORM_SERVICE, ALL_ENTITLEMENTS);
        mappings.put(AegisRoles.GATEWAY_OBSERVER, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.MODEL_READ
        ));
        mappings.put(AegisRoles.INGESTION_OPERATOR, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.TXN_INGEST_WRITE
        ));
        mappings.put(AegisRoles.FRAUD_OPERATOR, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.FEATURE_READ,
                AegisEntitlements.FRAUD_SCORE_EXECUTE,
                AegisEntitlements.DECISION_READ
        ));
        mappings.put(AegisRoles.FRAUD_ANALYST, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.FEATURE_READ,
                AegisEntitlements.DECISION_READ,
                AegisEntitlements.ALERT_READ,
                AegisEntitlements.CASE_READ,
                AegisEntitlements.RISK_READ
        ));
        mappings.put(AegisRoles.RISK_ANALYST, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.DECISION_READ,
                AegisEntitlements.RISK_READ,
                AegisEntitlements.STRESS_READ,
                AegisEntitlements.MODEL_READ
        ));
        mappings.put(AegisRoles.STRESS_OPERATOR, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.RISK_READ,
                AegisEntitlements.RISK_WRITE,
                AegisEntitlements.STRESS_EXECUTE,
                AegisEntitlements.STRESS_READ
        ));
        mappings.put(AegisRoles.ALERT_OPERATOR, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.ALERT_READ,
                AegisEntitlements.ALERT_WRITE,
                AegisEntitlements.CASE_READ
        ));
        mappings.put(AegisRoles.CASE_MANAGER, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.ALERT_READ,
                AegisEntitlements.CASE_READ,
                AegisEntitlements.CASE_WRITE,
                AegisEntitlements.DECISION_READ,
                AegisEntitlements.RISK_READ
        ));
        mappings.put(AegisRoles.MODEL_OPERATOR, Set.of(
                AegisEntitlements.GATEWAY_READ,
                AegisEntitlements.MODEL_READ,
                AegisEntitlements.MODEL_DEPLOY
        ));
        return Map.copyOf(mappings);
    }
}
