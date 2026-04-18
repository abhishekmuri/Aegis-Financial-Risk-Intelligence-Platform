# Aegis Mermaid Diagram Pack

This file contains presentation-ready Mermaid diagrams aligned to the current implementation of the Aegis Financial Risk Intelligence Platform.

Use these as the source of truth for:

- architecture decks
- system flow diagrams
- service interaction diagrams
- technical walkthroughs

## 1. System Context

```mermaid
flowchart LR
    Channels["Payment Channels / Core Banking / Mobile Apps / Merchant Systems"] --> Gateway["API Gateway\n:8090"]
    MarketFeeds["Market / Macro / Reference Data Providers"] --> Kafka["Kafka Event Backbone"]
    Channels --> Kafka
    Gateway --> Ingestion["Ingestion Service\n:8081"]
    Kafka --> Feature["Feature Service\n:8082"]
    Kafka --> Fraud["Fraud Service\n:8083"]
    Kafka --> Decision["Decision Service\n:8084"]
    Kafka --> Risk["Risk Service\n:8085"]
    Kafka --> Stress["Stress Service\n:8086"]
    Kafka --> Alert["Alert Service\n:8087"]
    Kafka --> Case["Case Service\n:8088"]
    Gateway --> Model["Model Service\n:8089"]
    Decision --> Analysts["Fraud Analysts / Risk Ops"]
    Alert --> Analysts
    Case --> Analysts
    Stress --> RiskLeads["Portfolio Risk / Treasury / Control Teams"]
```

## 2. Container / Service View

```mermaid
flowchart TB
    subgraph Edge["Edge Layer"]
        Gateway["API Gateway"]
    end

    subgraph Stream["Event Backbone"]
        Kafka["Kafka Cluster"]
    end

    subgraph Intelligence["Intelligence Layer"]
        Ingestion["Ingestion Service"]
        Feature["Feature Service"]
        Fraud["Fraud Service"]
        Decision["Decision Service"]
        Risk["Risk Service"]
        Stress["Stress Service"]
        Alert["Alert Service"]
        Case["Case Service"]
        Model["Model Service"]
    end

    subgraph Shared["Shared Platform Layer"]
        Common["aegis-common\nDomain + Events + Security + Reliability"]
    end

    subgraph Storage["Current Runtime State"]
        H2["H2\n(Ingestion Demo Persistence)"]
        Memory["In-Memory State\nRisk / Stress / Alert / Case / Decision"]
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

    Ingestion --> H2
    Decision --> Memory
    Risk --> Memory
    Stress --> Memory
    Alert --> Memory
    Case --> Memory

    Common --- Ingestion
    Common --- Feature
    Common --- Fraud
    Common --- Decision
    Common --- Risk
    Common --- Stress
    Common --- Alert
    Common --- Case
    Common --- Model
    Common --- Gateway
```

## 3. End-To-End Event Flow

```mermaid
flowchart LR
    Raw["txn.raw"] --> Normalized["txn.normalized"]
    Normalized --> Enriched["txn.enriched"]
    Normalized --> FeatureVector["fraud.features"]
    Normalized --> ScoreRequest["fraud.score.request"]
    ScoreRequest --> ScoreResult["fraud.score.result"]
    ScoreResult --> Decision["fraud.decision"]
    Decision --> Portfolio["risk.portfolio.snapshot"]
    Decision --> Exposure["risk.exposure.update"]
    Portfolio --> StressResult["stress.scenario.result"]
    Portfolio --> StressRec["stress.recommendation"]
    Decision --> Alerts["fraud.alerts"]
    StressResult --> Alerts
    Alerts --> Cases["case.events"]
    Alerts --> Audit["audit.events"]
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
    Ingestion->>Kafka: Publish txn.raw
    Ingestion->>Kafka: Publish txn.normalized

    Kafka->>Feature: Consume txn.normalized
    Feature->>Feature: Enrich with customer / merchant / device / watchlist
    Feature->>Kafka: Publish txn.enriched
    Feature->>Kafka: Publish fraud.features
    Feature->>Kafka: Publish fraud.score.request

    Kafka->>Fraud: Consume fraud.score.request
    Fraud->>Fraud: Rule score + anomaly score + ML score + ensemble
    Fraud->>Kafka: Publish fraud.score.result

    Kafka->>Decision: Consume fraud.score.result
    Decision->>Decision: Apply thresholds + stress-aware policies
    Decision->>Kafka: Publish fraud.decision

    Kafka->>Risk: Consume fraud.score.result
    Risk->>Risk: Update customer / account / merchant risk
    Kafka->>Risk: Consume fraud.decision
    Risk->>Risk: Build portfolio snapshot and exposure
    Risk->>Kafka: Publish risk snapshots and exposure update

    Kafka->>Alert: Consume fraud.decision
    Alert->>Kafka: Publish fraud.alerts if action required

    Kafka->>Case: Consume fraud.alerts
    Case->>Kafka: Publish case.events
```

## 5. Adaptive Stress Testing Sequence

```mermaid
sequenceDiagram
    participant Market as Market / Macro Feed
    participant Kafka as Kafka
    participant Risk as Risk Service
    participant Stress as Stress Service
    participant Decision as Decision Service
    participant Alert as Alert Service

    Market->>Kafka: Publish market.normalized
    Market->>Kafka: Publish macro.indicators

    Kafka->>Stress: Consume market.normalized
    Stress->>Stress: Update market calibration state

    Kafka->>Stress: Consume macro.indicators
    Stress->>Stress: Update macro calibration state

    Kafka->>Risk: Consume fraud.decision
    Risk->>Kafka: Publish risk.portfolio.snapshot

    Kafka->>Stress: Consume risk.portfolio.snapshot
    Stress->>Stress: Select scenario type
    Stress->>Stress: Calibrate shock magnitude and stress level
    Stress->>Kafka: Publish stress.scenario.result
    Stress->>Kafka: Publish stress.recommendation

    Kafka->>Decision: Consume stress.scenario.result
    Decision->>Decision: Refresh portfolio stress state cache

    Kafka->>Alert: Consume stress.scenario.result
    Alert->>Kafka: Publish fraud.alerts if stress breach exists
```

## 6. Fraud Scoring Internals

```mermaid
flowchart TB
    Features["Fraud Feature Vector"] --> Rule["RuleBasedFraudScoringStrategy"]
    Features --> Anomaly["AnomalyFraudScoringStrategy"]
    Features --> ML["MlFraudScoringStrategy"]
    Rule --> Ensemble["EnsembleFraudScoringStrategy"]
    Anomaly --> Ensemble
    ML --> Ensemble
    Ensemble --> Score["FraudScore\n(score + riskLevel + reasons)"]
    Score --> Decision["Decision Engine"]
```

## 7. Stress Engine Internals

```mermaid
flowchart LR
    Portfolio["risk.portfolio.snapshot"] --> Builder["Scenario Calibration"]
    Market["market.normalized"] --> Builder
    Macro["macro.indicators"] --> Builder
    Builder --> Runner["ScenarioRunnerFactory"]
    Runner --> MarketShock["Market Shock Runner"]
    Runner --> Liquidity["Liquidity Shock Runner"]
    Runner --> Counterparty["Counterparty Failure Runner"]
    Runner --> Regulatory["Regulatory Shock Runner"]
    Runner --> FraudWave["Fraud Wave Runner"]
    MarketShock --> Result["Stress Result"]
    Liquidity --> Result
    Counterparty --> Result
    Regulatory --> Result
    FraudWave --> Result
    Result --> Recommendation["Stress Recommendation"]
```

## 8. Presentation Storyline

```mermaid
flowchart TD
    A["Transaction Arrives"] --> B["Normalize and Enrich"]
    B --> C["Score Fraud Risk"]
    C --> D["Make Stress-Aware Decision"]
    D --> E["Update Rolling Exposure"]
    E --> F["Recalculate Portfolio Stress"]
    F --> G["Raise Alert / Open Case / Recommend Action"]
```

## Recommended Slide Order

1. System Context
2. Container / Service View
3. End-To-End Event Flow
4. Fraud Decisioning Sequence
5. Adaptive Stress Testing Sequence
6. Fraud Scoring Internals
7. Stress Engine Internals
8. Presentation Storyline
