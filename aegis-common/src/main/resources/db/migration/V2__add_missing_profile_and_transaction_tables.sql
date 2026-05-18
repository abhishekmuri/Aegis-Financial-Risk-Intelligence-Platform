CREATE TABLE IF NOT EXISTS transactions (
    id UUID PRIMARY KEY,
    external_reference VARCHAR(255),
    customer_id UUID,
    account_id UUID,
    merchant_id UUID,
    amount NUMERIC(19, 4),
    currency VARCHAR(16),
    type VARCHAR(32),
    status VARCHAR(32),
    occurred_at TIMESTAMP WITH TIME ZONE,
    country VARCHAR(255),
    region VARCHAR(255),
    city VARCHAR(255),
    device_id VARCHAR(255),
    ip_address VARCHAR(255),
    channel VARCHAR(128),
    correlation_id VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_transactions_customer_id ON transactions (customer_id);
CREATE INDEX IF NOT EXISTS idx_transactions_account_id ON transactions (account_id);
CREATE INDEX IF NOT EXISTS idx_transactions_merchant_id ON transactions (merchant_id);
CREATE INDEX IF NOT EXISTS idx_transactions_occurred_at ON transactions (occurred_at DESC);

CREATE TABLE IF NOT EXISTS customer_profiles (
    id UUID PRIMARY KEY,
    full_name VARCHAR(255),
    segment VARCHAR(128),
    risk_level VARCHAR(32),
    kyc_score NUMERIC(19, 4),
    watchlist_flags VARCHAR(255),
    onboarded_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_customer_profiles_risk_level ON customer_profiles (risk_level);

CREATE TABLE IF NOT EXISTS merchant_profiles (
    id UUID PRIMARY KEY,
    name VARCHAR(255),
    category_code VARCHAR(64),
    risk_level VARCHAR(32),
    country VARCHAR(255),
    region VARCHAR(255),
    city VARCHAR(255),
    chargeback_rate NUMERIC(19, 4),
    high_risk BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_merchant_profiles_risk_level ON merchant_profiles (risk_level);
CREATE INDEX IF NOT EXISTS idx_merchant_profiles_category_code ON merchant_profiles (category_code);

CREATE TABLE IF NOT EXISTS fraud_scores (
    id UUID PRIMARY KEY,
    transaction_id UUID,
    score NUMERIC(19, 4),
    risk_level VARCHAR(32),
    scoring_mode VARCHAR(32),
    reasons VARCHAR(2000),
    scored_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_fraud_scores_transaction_id ON fraud_scores (transaction_id);
CREATE INDEX IF NOT EXISTS idx_fraud_scores_scored_at ON fraud_scores (scored_at DESC);
