-- Aegis Multi-Tenant Database Initialization Script
-- PostgreSQL 15+

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Enable Row-Level Security
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ============================================================================
-- TENANT MANAGEMENT
-- ============================================================================

CREATE TABLE tenants (
    tenant_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_name VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_tenants_name ON tenants(tenant_name);
CREATE INDEX idx_tenants_status ON tenants(status);

-- ============================================================================
-- MULTI-TENANT CORE TABLES
-- ============================================================================

-- Transactions (Multi-Tenant)
CREATE TABLE transactions (
    transaction_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    customer_id UUID NOT NULL,
    account_id UUID NOT NULL,
    merchant_id UUID NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    transaction_type VARCHAR(50) NOT NULL,
    channel VARCHAR(50) NOT NULL,
    country VARCHAR(2),
    region VARCHAR(100),
    city VARCHAR(100),
    device_id VARCHAR(255),
    ip_address VARCHAR(45),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    correlation_id VARCHAR(255) UNIQUE,
    idempotency_key VARCHAR(255) UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_transactions_tenant ON transactions(tenant_id);
CREATE INDEX idx_transactions_customer ON transactions(tenant_id, customer_id);
CREATE INDEX idx_transactions_account ON transactions(tenant_id, account_id);
CREATE INDEX idx_transactions_merchant ON transactions(tenant_id, merchant_id);
CREATE INDEX idx_transactions_created ON transactions(tenant_id, created_at DESC);
CREATE INDEX idx_transactions_correlation ON transactions(correlation_id);

-- Fraud Scores (Multi-Tenant)
CREATE TABLE fraud_scores (
    score_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    transaction_id UUID NOT NULL,
    fraud_score NUMERIC(5,4) NOT NULL,
    risk_level VARCHAR(20) NOT NULL CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    scoring_mode VARCHAR(50) NOT NULL CHECK (scoring_mode IN ('RULE_BASED', 'ANOMALY', 'ML', 'ENSEMBLE')),
    rule_score NUMERIC(5,4),
    anomaly_score NUMERIC(5,4),
    ml_score NUMERIC(5,4),
    ensemble_score NUMERIC(5,4),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE CASCADE
);

CREATE INDEX idx_fraud_scores_tenant ON fraud_scores(tenant_id);
CREATE INDEX idx_fraud_scores_transaction ON fraud_scores(tenant_id, transaction_id);
CREATE INDEX idx_fraud_scores_risk_level ON fraud_scores(tenant_id, risk_level);

-- Decisions (Multi-Tenant)
CREATE TABLE decisions (
    decision_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    transaction_id UUID NOT NULL,
    decision_status VARCHAR(20) NOT NULL CHECK (decision_status IN ('APPROVE', 'REVIEW', 'HOLD', 'DECLINE', 'ESCALATE')),
    risk_level VARCHAR(20) NOT NULL,
    stress_level VARCHAR(20) NOT NULL CHECK (stress_level IN ('BASELINE', 'ELEVATED', 'SEVERE')),
    policy_applied VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE CASCADE
);

CREATE INDEX idx_decisions_tenant ON decisions(tenant_id);
CREATE INDEX idx_decisions_transaction ON decisions(tenant_id, transaction_id);
CREATE INDEX idx_decisions_status ON decisions(tenant_id, decision_status);

-- Risk Snapshots (Multi-Tenant)
CREATE TABLE risk_snapshots (
    snapshot_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    entity_id UUID NOT NULL,
    entity_type VARCHAR(20) NOT NULL CHECK (entity_type IN ('CUSTOMER', 'ACCOUNT', 'MERCHANT', 'PORTFOLIO')),
    rolling_fraud_score NUMERIC(5,4) NOT NULL,
    exposure_score NUMERIC(19,2) NOT NULL,
    risk_level VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_risk_snapshots_tenant ON risk_snapshots(tenant_id);
CREATE INDEX idx_risk_snapshots_entity ON risk_snapshots(tenant_id, entity_id, entity_type);
CREATE INDEX idx_risk_snapshots_created ON risk_snapshots(tenant_id, created_at DESC);

-- Stress Results (Multi-Tenant)
CREATE TABLE stress_results (
    result_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    portfolio_id UUID NOT NULL,
    scenario_type VARCHAR(50) NOT NULL CHECK (scenario_type IN ('MARKET_SHOCK', 'LIQUIDITY_SHOCK', 'COUNTERPARTY_FAILURE', 'REGULATORY_SHOCK', 'FRAUD_WAVE', 'PORTFOLIO_DRAWDOWN')),
    stress_level VARCHAR(20) NOT NULL,
    projected_loss NUMERIC(19,2) NOT NULL,
    capital_impact NUMERIC(19,2) NOT NULL,
    liquidity_impact NUMERIC(19,2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_stress_results_tenant ON stress_results(tenant_id);
CREATE INDEX idx_stress_results_portfolio ON stress_results(tenant_id, portfolio_id);
CREATE INDEX idx_stress_results_scenario ON stress_results(tenant_id, scenario_type);

-- Alerts (Multi-Tenant)
CREATE TABLE alerts (
    alert_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    transaction_id UUID NOT NULL,
    alert_severity VARCHAR(20) NOT NULL CHECK (alert_severity IN ('CRITICAL', 'HIGH', 'WARNING')),
    alert_message TEXT NOT NULL,
    alert_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    acknowledged_at TIMESTAMP,
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE CASCADE
);

CREATE INDEX idx_alerts_tenant ON alerts(tenant_id);
CREATE INDEX idx_alerts_transaction ON alerts(tenant_id, transaction_id);
CREATE INDEX idx_alerts_severity ON alerts(tenant_id, alert_severity);

-- Cases (Multi-Tenant)
CREATE TABLE cases (
    case_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    alert_id UUID NOT NULL,
    case_status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (case_status IN ('OPEN', 'IN_PROGRESS', 'ESCALATED', 'CLOSED')),
    assigned_to VARCHAR(100),
    priority VARCHAR(20) DEFAULT 'MEDIUM' CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (alert_id) REFERENCES alerts(alert_id) ON DELETE CASCADE
);

CREATE INDEX idx_cases_tenant ON cases(tenant_id);
CREATE INDEX idx_cases_alert ON cases(tenant_id, alert_id);
CREATE INDEX idx_cases_status ON cases(tenant_id, case_status);

-- Trade Settlements (Multi-Tenant)
CREATE TABLE trade_settlements (
    settlement_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    transaction_id UUID NOT NULL,
    settlement_status VARCHAR(20) NOT NULL CHECK (settlement_status IN ('PENDING', 'IN_PROGRESS', 'SETTLED', 'FAILED')),
    counterparty_id UUID NOT NULL,
    amount NUMERIC(19,2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    trade_type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE,
    FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id) ON DELETE CASCADE
);

CREATE INDEX idx_trade_settlements_tenant ON trade_settlements(tenant_id);
CREATE INDEX idx_trade_settlements_counterparty ON trade_settlements(tenant_id, counterparty_id);
CREATE INDEX idx_trade_settlements_status ON trade_settlements(tenant_id, settlement_status);

-- Audit Log (Multi-Tenant, Immutable)
CREATE TABLE audit_log (
    log_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    old_values JSONB,
    new_values JSONB,
    ip_address VARCHAR(45),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_audit_log_tenant ON audit_log(tenant_id);
CREATE INDEX idx_audit_log_entity ON audit_log(tenant_id, entity_type, entity_id);
CREATE INDEX idx_audit_log_created ON audit_log(tenant_id, created_at DESC);

-- ============================================================================
-- TENANT CONFIGURATION
-- ============================================================================

CREATE TABLE tenant_configs (
    config_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id UUID NOT NULL UNIQUE,
    fraud_threshold_rule_based NUMERIC(5,4) DEFAULT 0.70,
    fraud_threshold_anomaly NUMERIC(5,4) DEFAULT 0.65,
    fraud_threshold_ml NUMERIC(5,4) DEFAULT 0.72,
    fraud_threshold_ensemble NUMERIC(5,4) DEFAULT 0.68,
    decision_escalate_threshold NUMERIC(5,4) DEFAULT 0.97,
    decision_decline_threshold NUMERIC(5,4) DEFAULT 0.85,
    decision_hold_threshold NUMERIC(5,4) DEFAULT 0.60,
    decision_review_threshold NUMERIC(5,4) DEFAULT 0.48,
    rate_limit_per_minute INT DEFAULT 10000,
    cache_ttl_minutes INT DEFAULT 60,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    FOREIGN KEY (tenant_id) REFERENCES tenants(tenant_id) ON DELETE CASCADE
);

CREATE INDEX idx_tenant_configs_tenant ON tenant_configs(tenant_id);

-- ============================================================================
-- ROW-LEVEL SECURITY POLICIES
-- ============================================================================

-- Enable RLS on all tables
ALTER TABLE transactions ENABLE ROW LEVEL SECURITY;
ALTER TABLE fraud_scores ENABLE ROW LEVEL SECURITY;
ALTER TABLE decisions ENABLE ROW LEVEL SECURITY;
ALTER TABLE risk_snapshots ENABLE ROW LEVEL SECURITY;
ALTER TABLE stress_results ENABLE ROW LEVEL SECURITY;
ALTER TABLE alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE cases ENABLE ROW LEVEL SECURITY;
ALTER TABLE trade_settlements ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_log ENABLE ROW LEVEL SECURITY;
ALTER TABLE tenant_configs ENABLE ROW LEVEL SECURITY;

-- Transactions RLS
CREATE POLICY transactions_tenant_isolation ON transactions
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Fraud Scores RLS
CREATE POLICY fraud_scores_tenant_isolation ON fraud_scores
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Decisions RLS
CREATE POLICY decisions_tenant_isolation ON decisions
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Risk Snapshots RLS
CREATE POLICY risk_snapshots_tenant_isolation ON risk_snapshots
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Stress Results RLS
CREATE POLICY stress_results_tenant_isolation ON stress_results
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Alerts RLS
CREATE POLICY alerts_tenant_isolation ON alerts
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Cases RLS
CREATE POLICY cases_tenant_isolation ON cases
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Trade Settlements RLS
CREATE POLICY trade_settlements_tenant_isolation ON trade_settlements
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Audit Log RLS
CREATE POLICY audit_log_tenant_isolation ON audit_log
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- Tenant Configs RLS
CREATE POLICY tenant_configs_tenant_isolation ON tenant_configs
    FOR ALL USING (tenant_id = current_setting('app.tenant_id')::uuid);

-- ============================================================================
-- INITIAL DATA
-- ============================================================================

-- Insert sample tenants
INSERT INTO tenants (tenant_id, tenant_name, status) VALUES
    ('550e8400-e29b-41d4-a716-446655440000', 'Global Bank International', 'ACTIVE'),
    ('550e8400-e29b-41d4-a716-446655440001', 'Regional Finance Corp', 'ACTIVE'),
    ('550e8400-e29b-41d4-a716-446655440002', 'Trade Finance Hub', 'ACTIVE')
ON CONFLICT DO NOTHING;

-- Insert default configurations for tenants
INSERT INTO tenant_configs (tenant_id, fraud_threshold_rule_based, fraud_threshold_anomaly, fraud_threshold_ml, fraud_threshold_ensemble)
SELECT tenant_id, 0.70, 0.65, 0.72, 0.68 FROM tenants
ON CONFLICT (tenant_id) DO NOTHING;

-- ============================================================================
-- GRANTS
-- ============================================================================

GRANT USAGE ON SCHEMA public TO postgres;
GRANT CREATE ON SCHEMA public TO postgres;
GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO postgres;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO postgres;

-- ============================================================================
-- CREATED MESSAGE
-- ============================================================================

-- Database initialization complete
SELECT 'Aegis Multi-Tenant Database Initialized Successfully' as status;

