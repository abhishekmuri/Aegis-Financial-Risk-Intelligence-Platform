CREATE TABLE IF NOT EXISTS decisions (
    id UUID PRIMARY KEY,
    transaction_id UUID NOT NULL,
    decision_status VARCHAR(32) NOT NULL,
    risk_level VARCHAR(32) NOT NULL,
    stress_level VARCHAR(32) NOT NULL,
    policy_name VARCHAR(128) NOT NULL,
    rationale TEXT,
    decided_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_decisions_transaction_id ON decisions (transaction_id);

CREATE TABLE IF NOT EXISTS risk_exposures (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL,
    expected_loss NUMERIC(19, 4) NOT NULL,
    value_at_risk NUMERIC(19, 4) NOT NULL,
    liquidity_stress NUMERIC(19, 4) NOT NULL,
    operational_risk NUMERIC(19, 4) NOT NULL,
    stress_level VARCHAR(32) NOT NULL,
    calculated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_risk_exposures_portfolio_calculated ON risk_exposures (portfolio_id, calculated_at DESC);

CREATE TABLE IF NOT EXISTS portfolio_snapshots (
    id UUID PRIMARY KEY,
    portfolio_id UUID NOT NULL,
    portfolio_name VARCHAR(255) NOT NULL,
    gross_exposure NUMERIC(19, 4) NOT NULL,
    net_exposure NUMERIC(19, 4) NOT NULL,
    liquidity_buffer NUMERIC(19, 4) NOT NULL,
    captured_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_portfolio_snapshots_portfolio_captured ON portfolio_snapshots (portfolio_id, captured_at DESC);

CREATE TABLE IF NOT EXISTS stress_scenarios (
    id UUID PRIMARY KEY,
    scenario_type VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    stress_level VARCHAR(32) NOT NULL,
    shock_magnitude NUMERIC(12, 4) NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE IF NOT EXISTS stress_results (
    id UUID PRIMARY KEY,
    scenario_id UUID NOT NULL,
    portfolio_id UUID NOT NULL,
    projected_loss NUMERIC(19, 4) NOT NULL,
    capital_impact NUMERIC(19, 4) NOT NULL,
    liquidity_impact NUMERIC(19, 4) NOT NULL,
    stress_level VARCHAR(32) NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    summary TEXT
);

CREATE INDEX IF NOT EXISTS idx_stress_results_portfolio_completed ON stress_results (portfolio_id, completed_at DESC);

CREATE TABLE IF NOT EXISTS alerts (
    id UUID PRIMARY KEY,
    entity_id UUID NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    acknowledged BOOLEAN NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_alerts_created_at ON alerts (created_at DESC);

CREATE TABLE IF NOT EXISTS case_records (
    id UUID PRIMARY KEY,
    alert_id UUID NOT NULL,
    status VARCHAR(32) NOT NULL,
    assigned_to VARCHAR(255),
    notes TEXT,
    opened_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_case_records_opened_at ON case_records (opened_at DESC);
