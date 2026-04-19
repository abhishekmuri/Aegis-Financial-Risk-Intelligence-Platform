# Aegis Phase 2 Kubernetes Stack

Apply the manifests in this order:

1. `namespace.yaml`
2. `platform-config.yaml`
3. `platform-secrets.example.yaml` copied to a real `Secret`
4. `dependencies.yaml`
5. `applications.yaml`

Notes:

- Kafka is assumed to be provided by an existing Strimzi or managed Kafka installation.
- Jaeger receives OTLP traces on port `4318`.
- PostgreSQL, Redis, and MLflow are included for Phase 2 local-cluster validation.
- Replace the placeholder image names with your published container images before deployment.
