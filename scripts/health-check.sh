#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Health Check
# Purpose: Check health status of all services
################################################################################

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Health Check"
echo "================================================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Services configuration
declare -A SERVICES=(
    ["aegis-api-gateway"]="8080"
    ["aegis-ingestion-service"]="8081"
    ["aegis-feature-service"]="8082"
    ["aegis-fraud-service"]="8083"
    ["aegis-decision-service"]="8084"
    ["aegis-risk-service"]="8085"
    ["aegis-stress-service"]="8086"
    ["aegis-alert-service"]="8087"
    ["aegis-case-service"]="8088"
    ["aegis-model-service"]="8089"
)

# Infrastructure services
INFRA_SERVICES=(
    "PostgreSQL:aegis-postgres:5432"
    "Redis:aegis-redis:6379"
    "Kafka:aegis-kafka:9092"
    "Jaeger:aegis-jaeger:16686"
    "MLflow:aegis-mlflow:5000"
    "Kafdrop:aegis-kafdrop:9000"
)

echo -e "${BLUE}Infrastructure Status:${NC}"
echo ""

for SERVICE_INFO in "${INFRA_SERVICES[@]}"; do
    IFS=':' read -r NAME CONTAINER PORT <<< "$SERVICE_INFO"

    if docker ps | grep -q "$CONTAINER"; then
        echo -e "${GREEN}✓${NC} $NAME (container: $CONTAINER, port: $PORT)"
    else
        echo -e "${RED}✗${NC} $NAME (not running)"
    fi
done

echo ""
echo -e "${BLUE}Microservices Status:${NC}"
echo ""

HEALTHY=0
UNHEALTHY=0

for SERVICE in "${!SERVICES[@]}"; do
    PORT=${SERVICES[$SERVICE]}

    # Check if service is responding
    RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" "http://localhost:$PORT/actuator/health" 2>/dev/null || echo "000")

    if [ "$RESPONSE" == "200" ]; then
        echo -e "${GREEN}✓${NC} $SERVICE (http://localhost:$PORT) - UP"
        HEALTHY=$((HEALTHY + 1))
    else
        echo -e "${RED}✗${NC} $SERVICE (http://localhost:$PORT) - DOWN (HTTP $RESPONSE)"
        UNHEALTHY=$((UNHEALTHY + 1))
    fi
done

echo ""
echo "================================================================================"
echo -e "${BLUE}Summary:${NC}"
echo "  Healthy Services:   ${GREEN}$HEALTHY${NC}"
echo "  Unhealthy Services: ${RED}$UNHEALTHY${NC}"
echo ""

if [ $UNHEALTHY -gt 0 ]; then
    echo -e "${YELLOW}⚠ Note: Check if services have been started with:${NC}"
    echo "  ./scripts/start-all.sh"
    echo "  or"
    echo "  ./scripts/start-services.sh"
fi

echo ""
echo -e "${BLUE}Infrastructure Details:${NC}"
echo ""
echo "PostgreSQL:"
echo "  Connection: psql postgresql://aegis@localhost:5432/aegis"
echo ""
echo "Redis:"
echo "  Connection: redis-cli -h localhost -p 6379"
echo ""
echo "Kafka:"
echo "  Bootstrap: localhost:9092"
echo "  Kafdrop UI: http://localhost:9000"
echo ""
echo "Jaeger:"
echo "  UI: http://localhost:16686"
echo ""
echo "MLflow:"
echo "  UI: http://localhost:5000"
echo ""
echo "================================================================================"

