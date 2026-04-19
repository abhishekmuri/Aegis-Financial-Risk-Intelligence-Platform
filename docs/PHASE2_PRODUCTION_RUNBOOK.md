# Phase 2 Production Runbook

## What Phase 2 Adds

- Redis-backed distributed state caching for feature, decision, risk, stress, alert, case, and model metadata flows
- PostgreSQL-ready persistence adapters for decision, risk, stress, alert, and case services
- Flyway-managed relational schema bootstrap
- OAuth2/JWT and mTLS-aware shared web security
- OpenTelemetry/OTLP tracing hooks for Jaeger
- MLflow registry integration hooks for model rollout and drift metadata
- Local runtime support for PostgreSQL, Redis, Jaeger, Kafka, and MLflow
- Kubernetes deployment manifests for the Phase 2 platform

## Local Runtime

Start dependencies:

```bash
docker compose up -d
```

Key endpoints:

- Kafka UI: `http://localhost:9000`
- Jaeger UI: `http://localhost:16686`
- MLflow UI: `http://localhost:5000`
- PostgreSQL: `localhost:5432`
- Redis: `localhost:6379`

Recommended env for service startup:

```bash
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
export AEGIS_REDIS_HOST=localhost
export AEGIS_REDIS_PORT=6379
export AEGIS_TRACING_ENABLED=true
export AEGIS_OTLP_TRACING_ENDPOINT=http://localhost:4318/v1/traces
export AEGIS_MLFLOW_TRACKING_URI=http://localhost:5000
export AEGIS_JWT_SECRET=replace-me
export AEGIS_DATA_ENCRYPTION_KEY=replace-with-32-byte-key
```

For PostgreSQL-backed services, point the service-specific database URL env var at:

```text
jdbc:postgresql://localhost:5432/aegis
```

## Kubernetes Runtime

The Phase 2 manifests live in [k8s/phase2/README.md](/Users/abhishekmurikipudi/Documents/Aegis%20Financial%20Risk%20Intelligence%20Platform/k8s/phase2/README.md).

Apply in this order:

1. `namespace.yaml`
2. `platform-config.yaml`
3. create a real secret from `platform-secrets.example.yaml`
4. `dependencies.yaml`
5. `applications.yaml`

## Verification

Build verification:

```bash
mvn test
mvn package
```

Operational verification:

- `/actuator/health` for each service
- Jaeger trace arrival over OTLP
- Redis key activity under the `aegis:` prefix
- PostgreSQL tables created by Flyway
- MLflow model rollout events emitted from `aegis-model-service`
