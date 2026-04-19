# Aegis Financial Risk Intelligence Platform

This file is the technical architecture narrative for the project.

Related references:

- [PROJECT_SUMMARY.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/PROJECT_SUMMARY.md)
- [MERMAID_DIAGRAMS.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/docs/MERMAID_DIAGRAMS.md)
- [PHASE2_PRODUCTION_RUNBOOK.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/docs/PHASE2_PRODUCTION_RUNBOOK.md)

## Executive Summary

Aegis is a Java 21, Spring Boot, Kafka-driven financial risk intelligence platform built as a modular microservices system. It combines real-time transaction fraud detection with adaptive portfolio stress testing so an enterprise can evaluate both micro-level transaction risk and macro-level balance-sheet resilience in one operating model.

The platform is organized around event streams, deterministic scoring and decision policies, rolling risk aggregation, and scenario-based stress simulation. It is designed to be auditable, extensible, and ready for enterprise hardening. Diagrams are intentionally kept in `docs/MERMAID_DIAGRAMS.md` so this document can stay focused on architecture explanation rather than duplicated visuals.

## Core Business Objective

The platform answers two questions continuously:

1. Should this transaction be approved, reviewed, declined, held, or escalated right now?
2. How exposed is the institution or portfolio if market, liquidity, regulatory, or fraud conditions worsen?

## High-Level Capability Map

- `aegis-ingestion-service`
  Receives raw transactions and publishes normalized transaction events.
- `aegis-feature-service`
  Enriches transactions with customer, merchant, watchlist, and device context and derives fraud features.
- `aegis-fraud-service`
  Runs rule-based, anomaly, ML, and ensemble fraud scoring.
- `aegis-decision-service`
  Converts fraud scores and portfolio stress state into operational decisions.
- `aegis-risk-service`
  Maintains rolling customer, account, merchant, and portfolio risk snapshots.
- `aegis-stress-service`
  Runs stress scenarios using market, macro, and portfolio inputs and publishes results plus recommendations.
- `aegis-alert-service`
  Raises actionable alerts from fraud and stress outcomes.
- `aegis-case-service`
  Opens investigation cases for non-trivial alerts.
- `aegis-model-service`
  Tracks model catalog, rollout, and drift state.
- `aegis-api-gateway`
  Entry point for consumers with rate limiting and shared security controls.
- `aegis-common`
  Shared domain models, Kafka contracts, security, reliability, encryption, topic config, and startup/runtime conventions.

## Service Port Map

- `8081` ingestion
- `8082` feature
- `8083` fraud
- `8084` decision
- `8085` risk
- `8086` stress
- `8087` alert
- `8088` case
- `8089` model
- `8090` api-gateway

## End-To-End Flow

### 1. Transaction Intelligence Flow

1. A raw transaction enters the ingestion service.
2. Ingestion publishes `txn.raw` and `txn.normalized`.
3. Feature service consumes `txn.normalized`, applies entity context from `customer.events`, `merchant.events`, `watchlist.events`, and `device.events`, then publishes:
   - `txn.enriched`
   - `fraud.features`
   - `fraud.score.request`
4. Fraud service evaluates the transaction using:
   - rule-based logic
   - anomaly scoring
   - ML-style weighted scoring
   - ensemble aggregation
5. Fraud service publishes `fraud.score.result`.
6. Decision service consumes the fraud score and combines it with the latest portfolio stress state.
7. Decision service publishes `fraud.decision`.

### 2. Rolling Risk Flow

1. Risk service consumes `fraud.score.result` and updates customer, account, and merchant risk snapshots.
2. Risk service consumes `fraud.decision` and derives a portfolio snapshot.
3. Risk service publishes:
   - `risk.customer.snapshot`
   - `risk.account.snapshot`
   - `risk.merchant.snapshot`
   - `risk.portfolio.snapshot`
   - `risk.exposure.update`

### 3. Adaptive Stress Flow

1. Stress service consumes:
   - `market.normalized`
   - `macro.indicators`
   - `risk.portfolio.snapshot`
2. It maintains live calibration state from market movements, macro indicators, and portfolio balance-sheet structure.
3. When a portfolio snapshot arrives, it selects a deterministic scenario and calibrates shock magnitude and stress level.
4. Stress service publishes:
   - `stress.scenario.result`
   - `stress.recommendation`
5. Decision and alert services consume the stress result to influence downstream outcomes.

### 4. Operations Flow

1. Alert service consumes `fraud.decision` and `stress.scenario.result`.
2. It emits actionable alerts on `fraud.alerts`.
3. Case service consumes `fraud.alerts` and opens cases on `case.events`.
4. Both alert and case services also publish `audit.events`.

## Event Topology

### Transaction Topics

- `txn.raw`
- `txn.normalized`
- `txn.enriched`
- `fraud.features`
- `fraud.score.request`
- `fraud.score.result`
- `fraud.decision`
- `fraud.alerts`

### Reference and Context Topics

- `customer.events`
- `merchant.events`
- `device.events`
- `watchlist.events`

### Risk Topics

- `risk.customer.snapshot`
- `risk.account.snapshot`
- `risk.merchant.snapshot`
- `risk.portfolio.snapshot`
- `risk.exposure.update`

### Market and Stress Topics

- `market.raw`
- `market.normalized`
- `macro.indicators`
- `stress.scenario.request`
- `stress.scenario.result`
- `stress.recommendation`

### Operational Governance Topics

- `case.events`
- `audit.events`
- `model.drift.events`
- `model.rollout.events`
- `deadletter.*`

## Architecture Style

### Structural Style

- Hexagonal architecture inside services
- Event-oriented integration between services
- Shared contracts in the common module
- Deterministic core logic with future AI and RL extension points

### Runtime Style

- synchronous REST for entry and inspection
- asynchronous Kafka for system-of-record event flow
- Redis-backed distributed cache support for shared runtime state
- PostgreSQL-ready persistence for decision, risk, stress, alert, and case state
- H2-friendly local configuration for developer and demo startup where needed

## Decisioning Logic

The decision engine is not just a fraud score mapper. It combines:

- fraud score thresholds
- fraud risk tier
- live portfolio stress state

It produces:

- `APPROVE`
- `REVIEW`
- `DECLINE`
- `HOLD`
- `ESCALATE`

This allows the same transaction to produce a different operational outcome under severe portfolio stress than under baseline conditions.

## Stress Testing Logic

The stress engine currently supports deterministic scenario families:

- market shock
- liquidity shock
- counterparty failure
- regulatory shock
- fraud wave

Calibration sources:

- market volatility and asset moves
- macro indicators such as inflation, rates, and unemployment
- portfolio leverage and liquidity posture

This gives you a credible adaptive stress-testing story even before plugging in a reinforcement learning policy.

## Security and Platform Controls

- OAuth2/JWT authentication
- service-to-service mTLS hooks
- secrets abstraction for env, file, Vault-style, and Secrets Manager-style references
- API gateway rate limiting
- encryption at rest for sensitive persisted fields
- Kafka correlation IDs and idempotency keys
- retry and dead-letter handling
- OpenTelemetry tracing hooks for Jaeger
- MLflow integration hooks for model lifecycle events

## Observability and Runtime Convention

Each service now starts with a standardized startup summary that logs:

- service name
- bound port
- base URL
- actuator URL
- health URL
- Kafka bootstrap servers
- active profiles

This makes local demos and operational troubleshooting much easier.

## Diagram Pack You Should Create

### 1. System Context Diagram

Show:

- external client or channel
- api gateway
- all microservices
- Kafka backbone
- operators or fraud analysts
- future model ops / market data providers

### 2. Container Diagram

Show:

- API Gateway
- domain services
- Kafka
- H2/demo persistence
- security plane
- observability plane

### 3. Event Flow Diagram

Show the main topic chain:

`txn.raw -> txn.normalized -> fraud.score.request -> fraud.score.result -> fraud.decision -> risk.portfolio.snapshot -> stress.scenario.result -> fraud.alerts -> case.events`

### 4. Sequence Diagram For Fraud Decisioning

Actors:

- Client
- Ingestion
- Feature
- Fraud
- Decision
- Risk
- Stress
- Alert
- Case

### 5. Sequence Diagram For Portfolio Stress Adaptation

Actors:

- Market Feed
- Macro Feed
- Risk Service
- Stress Service
- Decision Service
- Alert Service

## Presentation Narrative

Use this storyline:

“Aegis is a unified financial intelligence platform that sees both the transaction and the institution. At the transaction layer, it scores fraud in real time using engineered features, rules, anomaly logic, and ML-ready strategies. At the portfolio layer, it continuously recalibrates stress posture using market moves, macro indicators, and rolling exposure snapshots. Those two planes meet inside the decision engine, where transaction actions are no longer isolated from enterprise stress reality. The result is a platform that is modular, auditable, event-driven, and operationally scalable.”

## Demo Narrative

1. Start Kafka and Kafdrop.
2. Start all services.
3. Show each service startup summary and health endpoint.
4. Ingest a high-risk transaction.
5. Show topic movement in Kafdrop.
6. Explain how feature enrichment, scoring, decisioning, risk aggregation, and stress calibration interact.
7. Show alert creation and case opening.
8. Close with the model governance and security story.
