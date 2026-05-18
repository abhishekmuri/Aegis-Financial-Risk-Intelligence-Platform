package com.aegis.platform.common.security;

public final class AegisAuthorities {

    public static final String GATEWAY_READ = "ENTITLEMENT_" + AegisEntitlements.GATEWAY_READ;
    public static final String TXN_INGEST_WRITE = "ENTITLEMENT_" + AegisEntitlements.TXN_INGEST_WRITE;
    public static final String FEATURE_READ = "ENTITLEMENT_" + AegisEntitlements.FEATURE_READ;
    public static final String FRAUD_SCORE_EXECUTE = "ENTITLEMENT_" + AegisEntitlements.FRAUD_SCORE_EXECUTE;
    public static final String DECISION_EVALUATE = "ENTITLEMENT_" + AegisEntitlements.DECISION_EVALUATE;
    public static final String DECISION_READ = "ENTITLEMENT_" + AegisEntitlements.DECISION_READ;
    public static final String RISK_WRITE = "ENTITLEMENT_" + AegisEntitlements.RISK_WRITE;
    public static final String RISK_READ = "ENTITLEMENT_" + AegisEntitlements.RISK_READ;
    public static final String STRESS_EXECUTE = "ENTITLEMENT_" + AegisEntitlements.STRESS_EXECUTE;
    public static final String STRESS_READ = "ENTITLEMENT_" + AegisEntitlements.STRESS_READ;
    public static final String ALERT_WRITE = "ENTITLEMENT_" + AegisEntitlements.ALERT_WRITE;
    public static final String ALERT_READ = "ENTITLEMENT_" + AegisEntitlements.ALERT_READ;
    public static final String CASE_WRITE = "ENTITLEMENT_" + AegisEntitlements.CASE_WRITE;
    public static final String CASE_READ = "ENTITLEMENT_" + AegisEntitlements.CASE_READ;
    public static final String MODEL_READ = "ENTITLEMENT_" + AegisEntitlements.MODEL_READ;
    public static final String MODEL_DEPLOY = "ENTITLEMENT_" + AegisEntitlements.MODEL_DEPLOY;

    public static final String ROLE_PLATFORM_ADMIN = "ROLE_" + AegisRoles.PLATFORM_ADMIN;
    public static final String ROLE_PLATFORM_SERVICE = "ROLE_" + AegisRoles.PLATFORM_SERVICE;

    private AegisAuthorities() {
    }
}
