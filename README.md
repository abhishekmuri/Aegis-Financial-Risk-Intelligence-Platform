# Aegis Financial Risk Intelligence Platform

Java 21 Spring Boot multi-module financial risk intelligence platform built around Kafka event streams, fraud scoring, portfolio stress testing, and security-first microservice boundaries.

## What It Does

Aegis combines two core capabilities:

- real-time transaction fraud analysis using rules, anomaly signals, ML-style weighted scoring, and ensemble decisioning
- portfolio-level stress simulation using deterministic market, liquidity, counterparty, regulatory, and fraud-wave scenarios

The services are wired as an event-oriented platform:

`txn.raw -> txn.normalized -> txn.enriched -> fraud.score.request -> fraud.score.result -> fraud.decision -> fraud.alerts -> case.events`

In parallel, portfolio and market flows feed:

`risk.exposure.update -> risk.*.snapshot -> market.normalized -> stress.scenario.request -> stress.scenario.result -> stress.recommendation`

## Modules

- `aegis-common`: shared domain model, topic contracts, Kafka reliability, security, secrets, and encryption infrastructure
- `aegis-ingestion-service`: transaction intake, normalization, and audit emission
- `aegis-feature-service`: enrichment and fraud feature engineering
- `aegis-fraud-service`: rule/anomaly/ML/ensemble fraud scoring
- `aegis-decision-service`: threshold and stress-aware decision engine
- `aegis-risk-service`: rolling customer/account/merchant/portfolio risk snapshots
- `aegis-stress-service`: deterministic stress runners with market calibration
- `aegis-alert-service`: fraud/stress alert generation
- `aegis-case-service`: investigation case creation and updates
- `aegis-model-service`: model catalog and rollout hooks
- `aegis-api-gateway`: route catalog, health, and API rate limiting

## Security

The platform now includes:

- OAuth2/JWT request authentication via shared servlet filters
- service-to-service mTLS hooks for inbound certificate validation and outbound Java `HttpClient`
- secret resolution via `env:`, `file:`, `vault:`, and `aws-sm:` references
- API rate limiting in the gateway using a token-bucket filter
- data encryption at rest for sensitive JPA string fields

Default runtime configuration lives in [aegis-common/src/main/resources/application.yml](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/aegis-common/src/main/resources/application.yml).

## Demo Mode Without a Real Database

This repository can still be demoed in a credible way without a production database:

- `aegis-ingestion-service` already uses H2 for local/demo persistence
- the other services use in-memory caches for decision, stress, alert, and case state
- Kafka producers and consumers are wired, but controller-level demos still work even if you start only selected services

For a presentation/demo environment, this is a practical setup:

1. use H2 or in-memory state for local execution
2. run a local Kafka broker if you want the asynchronous flow
3. use the REST endpoints to demonstrate deterministic service behavior
4. run the Maven tests to prove key flows automatically

## Event Topics

- `txn.raw`
- `txn.normalized`
- `txn.enriched`
- `fraud.features`
- `fraud.score.request`
- `fraud.score.result`
- `fraud.decision`
- `fraud.alerts`
- `device.events`
- `merchant.events`
- `customer.events`
- `watchlist.events`
- `risk.exposure.update`
- `risk.customer.snapshot`
- `risk.account.snapshot`
- `risk.merchant.snapshot`
- `risk.portfolio.snapshot`
- `market.raw`
- `market.normalized`
- `macro.indicators`
- `stress.scenario.request`
- `stress.scenario.result`
- `stress.recommendation`
- `case.events`
- `model.drift.events`
- `model.rollout.events`
- `audit.events`

## Testing

The repository now includes runnable tests for:

- JWT authentication and at-rest encryption
- fraud scoring behavior
- stress-aware decisioning
- market-driven stress calibration
- gateway API rate limiting

Run the full test suite with:

```bash
mvn test
```

Build all modules with:

```bash
mvn package
```

## What Is Still Missing For True Production

The project is now demo-ready and buildable, but these are the next steps for a fully enterprise-hardened rollout:

- replace in-memory state stores with persistent adapters for every service
- add containerized infrastructure for Kafka and a real relational database
- add end-to-end cross-service integration tests with a broker and database
- add observability dashboards, tracing, and deployment manifests
- add CI pipelines that run `mvn test` and security checks on every change
