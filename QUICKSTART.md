# Aegis Quickstart

## What You Need

- Java 21
- Maven 3.9+
- Docker Desktop or Docker Engine

## Start Kafka

```bash
docker compose up -d
```

Kafka will be available at `localhost:9092`.
Kafdrop UI will be available at `http://localhost:9000`.

## Service Ports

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

## Start The Platform

Build everything first:

```bash
mvn clean package
```

Run any service:

```bash
mvn -pl aegis-ingestion-service spring-boot:run
```

Or run multiple terminals and start services in this order:

1. `aegis-ingestion-service`
2. `aegis-feature-service`
3. `aegis-fraud-service`
4. `aegis-decision-service`
5. `aegis-risk-service`
6. `aegis-stress-service`
7. `aegis-alert-service`
8. `aegis-case-service`
9. `aegis-model-service`
10. `aegis-api-gateway`

Each service now logs a startup summary with:

- service name
- bound port
- base URL
- actuator URL
- Kafka bootstrap servers

## Health Checks

Each service exposes:

- `/actuator/health`
- `/actuator/info`

Examples:

- `http://localhost:8081/actuator/health`
- `http://localhost:8086/actuator/health`
- `http://localhost:8090/actuator/health`

## Useful Environment Variables

- `KAFKA_BOOTSTRAP_SERVERS`
- `AEGIS_INGESTION_PORT`
- `AEGIS_FEATURE_PORT`
- `AEGIS_FRAUD_PORT`
- `AEGIS_DECISION_PORT`
- `AEGIS_RISK_PORT`
- `AEGIS_STRESS_PORT`
- `AEGIS_ALERT_PORT`
- `AEGIS_CASE_PORT`
- `AEGIS_MODEL_PORT`
- `AEGIS_GATEWAY_PORT`

## Why Services May Not Start

If Kafka is not running, Kafka-enabled services can fail during startup while Spring Kafka checks or creates topics. Start Kafka first with `docker compose up -d`, then launch the services.
