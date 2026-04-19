# Aegis Mermaid Diagram Library

## Document Purpose

This file is the single source of truth for Mermaid diagrams used by the project.

Use this file for:

- architecture visuals
- flow diagrams
- service interaction views
- presentation graphics

Do not place canonical Mermaid diagrams in `FINAL_STATUS.md` or `PROJECT_SUMMARY.md`.  
Those files should link here instead of duplicating diagram content.

Related references:

- [PROJECT_SUMMARY.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/PROJECT_SUMMARY.md)
- [docs/ARCHITECTURE_BLUEPRINT.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/docs/ARCHITECTURE_BLUEPRINT.md)
- [docs/PRESENTATION_DECK.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/docs/PRESENTATION_DECK.md)

## 1. System Context

```mermaid
flowchart LR
    Channels["Payment Channels / Core Banking / Merchant Apps"] --> Gateway["API Gateway"]
    Channels --> Kafka["Kafka Event Backbone"]
    Market["Market / Macro / Reference Feeds"] --> Kafka

    Gateway --> Ingestion["Ingestion Service"]
    Kafka --> Feature["Feature Service"]
    Kafka --> Fraud["Fraud Service"]
    Kafka --> Decision["Decision Service"]
    Kafka --> Risk["Risk Service"]
    Kafka --> Stress["Stress Service"]
    Kafka --> Alert["Alert Service"]
    Kafka --> Case["Case Service"]
    Gateway --> Model["Model Service"]

    Decision --> Ops["Fraud Ops / Risk Ops"]
    Alert --> Ops
    Case --> Ops
    Stress --> Treasury["Portfolio Risk / Treasury"]
```

## 2. Phase 2 Platform View

```mermaid
flowchart TB
    subgraph Edge["Edge Layer"]
        Gateway["API Gateway"]
    end

    subgraph Backbone["Event Backbone"]
        Kafka["Kafka Cluster"]
    end

    subgraph Services["Core Intelligence Services"]
        Ingestion["Ingestion"]
        Feature["Feature"]
        Fraud["Fraud"]
        Decision["Decision"]
        Risk["Risk"]
        Stress["Stress"]
        Alert["Alert"]
        Case["Case"]
        Model["Model"]
    end

    subgraph Shared["Shared Platform"]
        Common["aegis-common\nDomain + Events + Security + Reliability"]
    end

    subgraph Data["Data and State Plane"]
        Redis["Redis"]
        Postgres["PostgreSQL"]
        Mlflow["MLflow"]
    end

    subgraph Obs["Observability Plane"]
        Jaeger["Jaeger"]
        Metrics["Actuator / Metrics"]
    end

    Gateway --> Ingestion
    Ingestion --> Kafka
    Kafka --> Feature
    Kafka --> Fraud
    Kafka --> Decision
    Kafka --> Risk
    Kafka --> Stress
    Kafka --> Alert
    Kafka --> Case
    Model --> Kafka

    Feature --> Redis
    Decision --> Redis
    Risk --> Redis
    Stress --> Redis
    Model --> Redis

    Decision --> Postgres
    Risk --> Postgres
    Stress --> Postgres
    Alert --> Postgres
    Case --> Postgres

    Model --> Mlflow

    Gateway --> Metrics
    Ingestion --> Metrics
    Feature --> Metrics
    Fraud --> Metrics
    Decision --> Metrics
    Risk --> Metrics
    Stress --> Metrics
    Alert --> Metrics
    Case --> Metrics
    Model --> Metrics

    Metrics --> Jaeger

    Common --- Gateway
    Common --- Ingestion
    Common --- Feature
    Common --- Fraud
    Common --- Decision
    Common --- Risk
    Common --- Stress
    Common --- Alert
    Common --- Case
    Common --- Model
```

## 3. End-to-End Event Flow

```mermaid
flowchart LR
    Raw["txn.raw"] --> Normalized["txn.normalized"]
    Normalized --> Enriched["txn.enriched"]
    Normalized --> Features["fraud.features"]
    Normalized --> ScoreReq["fraud.score.request"]
    ScoreReq --> ScoreRes["fraud.score.result"]
    ScoreRes --> Decision["fraud.decision"]
    ScoreRes --> Exposure["risk.exposure.update"]
    Decision --> Customer["risk.customer.snapshot"]
    Decision --> Account["risk.account.snapshot"]
    Decision --> Merchant["risk.merchant.snapshot"]
    Decision --> Portfolio["risk.portfolio.snapshot"]
    Portfolio --> StressResult["stress.scenario.result"]
    Portfolio --> StressRec["stress.recommendation"]
    Decision --> Alerts["fraud.alerts"]
    StressResult --> Alerts
    Alerts --> Cases["case.events"]
    Decision --> Audit["audit.events"]
    Cases --> Audit
```

## 4. Fraud Decisioning Sequence

```mermaid
sequenceDiagram
    participant Channel as Channel / Core System
    participant Kafka as Kafka
    participant Ingestion as Ingestion Service
    participant Feature as Feature Service
    participant Fraud as Fraud Service
    participant Decision as Decision Service
    participant Risk as Risk Service
    participant Alert as Alert Service
    participant Case as Case Service

    Channel->>Ingestion: Submit transaction
    Ingestion->>Kafka: Publish txn.raw + txn.normalized

    Kafka->>Feature: Consume txn.normalized
    Feature->>Feature: Enrich with customer, merchant, device, watchlist
    Feature->>Kafka: Publish txn.enriched
    Feature->>Kafka: Publish fraud.features
    Feature->>Kafka: Publish fraud.score.request

    Kafka->>Fraud: Consume fraud.score.request
    Fraud->>Fraud: Rule + anomaly + ML + ensemble scoring
    Fraud->>Kafka: Publish fraud.score.result

    Kafka->>Decision: Consume fraud.score.result
    Decision->>Decision: Apply thresholds and live stress posture
    Decision->>Kafka: Publish fraud.decision

    Kafka->>Risk: Consume fraud.score.result and fraud.decision
    Risk->>Risk: Update rolling entity and portfolio state
    Risk->>Kafka: Publish risk snapshots and exposure updates

    Kafka->>Alert: Consume fraud.decision
    Alert->>Kafka: Publish fraud.alerts when action is required

    Kafka->>Case: Consume fraud.alerts
    Case->>Kafka: Publish case.events
```

## 5. Adaptive Stress Testing Sequence

```mermaid
sequenceDiagram
    participant Market as Market / Macro Feeds
    participant Kafka as Kafka
    participant Risk as Risk Service
    participant Stress as Stress Service
    participant Decision as Decision Service
    participant Alert as Alert Service

    Market->>Kafka: Publish market.normalized
    Market->>Kafka: Publish macro.indicators

    Kafka->>Stress: Consume market.normalized
    Stress->>Stress: Refresh market calibration state

    Kafka->>Stress: Consume macro.indicators
    Stress->>Stress: Refresh macro calibration state

    Kafka->>Risk: Consume transaction-driven decisions
    Risk->>Kafka: Publish risk.portfolio.snapshot

    Kafka->>Stress: Consume risk.portfolio.snapshot
    Stress->>Stress: Select scenario family
    Stress->>Stress: Calibrate shock magnitude and stress level
    Stress->>Kafka: Publish stress.scenario.result
    Stress->>Kafka: Publish stress.recommendation

    Kafka->>Decision: Consume stress.scenario.result
    Decision->>Decision: Update portfolio stress posture

    Kafka->>Alert: Consume stress.scenario.result
    Alert->>Kafka: Publish fraud.alerts when thresholds breach
```

## 6. Fraud Scoring Internals

```mermaid
flowchart TB
    Features["Fraud Feature Vector"] --> Rule["RuleBasedFraudScoringStrategy"]
    Features --> Anomaly["AnomalyFraudScoringStrategy"]
    Features --> Ml["MlFraudScoringStrategy"]
    Rule --> Ensemble["EnsembleFraudScoringStrategy"]
    Anomaly --> Ensemble
    Ml --> Ensemble
    Ensemble --> Score["FraudScore\nscore + confidence + reasons"]
    Score --> Decision["Decision Engine"]
```

## 7. Stress Engine Internals

```mermaid
flowchart LR
    Portfolio["risk.portfolio.snapshot"] --> Calibration["Scenario Calibration Layer"]
    Market["market.normalized"] --> Calibration
    Macro["macro.indicators"] --> Calibration
    Calibration --> Factory["ScenarioRunnerFactory"]
    Factory --> MarketShock["Market Shock Runner"]
    Factory --> Liquidity["Liquidity Shock Runner"]
    Factory --> Counterparty["Counterparty Failure Runner"]
    Factory --> Regulatory["Regulatory Shock Runner"]
    Factory --> FraudWave["Fraud Wave Runner"]
    MarketShock --> Result["StressResult"]
    Liquidity --> Result
    Counterparty --> Result
    Regulatory --> Result
    FraudWave --> Result
    Result --> Recommendation["Stress Recommendation"]
```

## 8. Kubernetes Deployment View

```mermaid
flowchart TB
    subgraph Cluster["Kubernetes Cluster"]
        Ingress["Ingress / API Entry"]

        subgraph Apps["Aegis Applications"]
            Gateway["api-gateway"]
            Ingestion["ingestion-service"]
            Feature["feature-service"]
            Fraud["fraud-service"]
            Decision["decision-service"]
            Risk["risk-service"]
            Stress["stress-service"]
            Alert["alert-service"]
            Case["case-service"]
            Model["model-service"]
        end

        subgraph Infra["Platform Dependencies"]
            Postgres["PostgreSQL"]
            Redis["Redis"]
            Jaeger["Jaeger"]
            Mlflow["MLflow"]
        end
    end

    Kafka["External Kafka / Managed Kafka"] --> Ingestion
    Kafka --> Feature
    Kafka --> Fraud
    Kafka --> Decision
    Kafka --> Risk
    Kafka --> Stress
    Kafka --> Alert
    Kafka --> Case
    Kafka --> Model

    Ingress --> Gateway
    Gateway --> Ingestion
    Gateway --> Decision
    Gateway --> Risk
    Gateway --> Stress
    Gateway --> Case

    Decision --> Postgres
    Risk --> Postgres
    Stress --> Postgres
    Alert --> Postgres
    Case --> Postgres

    Feature --> Redis
    Decision --> Redis
    Risk --> Redis
    Stress --> Redis
    Model --> Redis

    Model --> Mlflow
    Gateway --> Jaeger
    Stress --> Jaeger
    Decision --> Jaeger
```

## Recommended Usage

- `System Context` for executive and architecture overview slides
- `Phase 2 Platform View` for current-state deployment and component overview
- `End-to-End Event Flow` for the main product flow slide
- `Fraud Decisioning Sequence` for transaction flow explanation
- `Adaptive Stress Testing Sequence` for risk and resilience explanation
- `Fraud Scoring Internals` for technical deep-dive on scoring
- `Stress Engine Internals` for technical deep-dive on scenario execution
- `Kubernetes Deployment View` for deployment and production-readiness discussion
