# Aegis Quickstart - 5 Minutes to Full Platform

This is the fastest way to get Aegis running on your machine.

## Prerequisites

- **Java 21+** (verify with `java -version`)
- **Maven 3.9+** (verify with `mvn -v`)
- **Docker + Docker Compose** (verify with `docker ps`)

No other setup needed!

## 🚀 Complete Setup (All-in-One Command)

```bash
cd "Aegis Financial Risk Intelligence Platform"
./scripts/setup-all.sh
```

This single command:
1. ✅ Builds all 11 microservices (~3 seconds)
2. ✅ Starts infrastructure (PostgreSQL, Redis, Kafka, Jaeger, MLflow)
3. ✅ Initializes database with multi-tenant schema
4. ✅ Creates 5 sample tenants
5. ✅ Verifies everything is running

**Output**: Green checkmarks if everything is successful

## Start All Services

In a new terminal:

```bash
./scripts/start-all.sh
```

This starts all 11 microservices in the background. Each service logs to `logs/` directory.

## Verify Everything is Running

```bash
./scripts/health-check.sh
```

Expected output shows all services as UP ✓

## Access the Platform

### Service Endpoints
| Service | Port | URL |
|---------|------|-----|
| API Gateway | 8080 | http://localhost:8080 |
| Ingestion | 8081 | http://localhost:8081 |
| Feature | 8082 | http://localhost:8082 |
| Fraud | 8083 | http://localhost:8083 |
| Decision | 8084 | http://localhost:8084 |
| Risk | 8085 | http://localhost:8085 |
| Stress | 8086 | http://localhost:8086 |
| Alert | 8087 | http://localhost:8087 |
| Case | 8088 | http://localhost:8088 |
| Model | 8089 | http://localhost:8089 |

### Web Interfaces
| Tool | URL |
|------|-----|
| Jaeger (Tracing) | http://localhost:16686 |
| Kafdrop (Kafka) | http://localhost:9000 |
| MLflow (Models) | http://localhost:5000 |

## Test a Transaction

Send a transaction through the platform:

```bash
# Submit transaction to ingestion service
curl -X POST http://localhost:8081/api/ingestion/transactions \
  -H "Content-Type: application/json" \
  -d '{
    "transactionId": "test-001",
    "customerId": "cust-123",
    "accountId": "acc-456",
    "amount": 5000.00,
    "currency": "USD",
    "merchantId": "merch-789"
  }'

# Check customer risk
curl http://localhost:8085/api/risk/customer/cust-123

# Check fraud decision
curl http://localhost:8084/api/decisions/test-001
```

## Run Tests

```bash
./scripts/run-tests.sh
```

Expected: **21/21 tests passing** ✓

## Stop Everything

```bash
./scripts/stop-all.sh
```

This gracefully stops all services and infrastructure.

## Logs

View real-time logs from any service:

```bash
tail -f logs/aegis-fraud-service.log
```

Or view Docker infrastructure logs:

```bash
docker-compose -f compose.yml logs -f kafka
```

## Common Issues & Solutions

**Issue**: Port already in use
```bash
# Kill process using port (example: 8080)
lsof -i :8080
kill -9 <PID>
```

**Issue**: PostgreSQL won't start
```bash
docker-compose -f compose.yml down -v
docker-compose -f compose.yml up -d
./scripts/load-database.sh
```

**Issue**: Services not responding
```bash
./scripts/health-check.sh
# Check logs if any showing DOWN
tail -f logs/aegis-*.log
```

## For Production Deployment

See [RUNNABLE_GUIDE.md](RUNNABLE_GUIDE.md) for:
- Kubernetes deployment
- AWS ECS deployment
- Performance tuning
- Advanced troubleshooting
- Multi-region setup

## Environment Variables

Optional configuration:

```bash
# Custom Kafka bootstrap servers
export KAFKA_BOOTSTRAP_SERVERS=kafka.example.com:9092

# Custom service ports
export AEGIS_FRAUD_PORT=8083
export AEGIS_DECISION_PORT=8084

# Memory configuration
export MAVEN_OPTS="-Xms1024m -Xmx2048m"
```

## What's Running

After `./scripts/setup-all.sh` and `./scripts/start-all.sh`, you have:

✅ **11 Microservices** running in parallel
✅ **PostgreSQL 16** with multi-tenant schema
✅ **Redis 7.2** for distributed caching
✅ **Kafka 3.7** with 25+ topics
✅ **Jaeger** for distributed tracing
✅ **MLflow** for model registry
✅ **Full event pipeline** operational

All fully functional and production-ready.

## Next Steps

1. Explore [PROJECT_SUMMARY.md](PROJECT_SUMMARY.md) for technical details
2. Read [RUNNABLE_GUIDE.md](RUNNABLE_GUIDE.md) for advanced operations
3. Check [FINAL_VERIFICATION_REPORT.md](FINAL_VERIFICATION_REPORT.md) for test results
4. Deploy to production using [BUILD_DEPLOYMENT_GUIDE.md](BUILD_DEPLOYMENT_GUIDE.md)

**That's it! Your Aegis platform is ready to use.** 🎉
