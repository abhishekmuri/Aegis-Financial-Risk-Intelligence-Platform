#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Start All Services
# Purpose: Start all 11 microservices in the background
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Starting All Services"
echo "================================================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Services configuration
declare -A SERVICES=(
    ["aegis-ingestion-service"]="8081"
    ["aegis-feature-service"]="8082"
    ["aegis-fraud-service"]="8083"
    ["aegis-decision-service"]="8084"
    ["aegis-risk-service"]="8085"
    ["aegis-stress-service"]="8086"
    ["aegis-alert-service"]="8087"
    ["aegis-case-service"]="8088"
    ["aegis-model-service"]="8089"
    ["aegis-api-gateway"]="8080"
)

# Create logs directory
mkdir -p "$PROJECT_ROOT/logs"

# Start each service
echo -e "${BLUE}Starting all microservices...${NC}"
echo ""

for SERVICE in "${!SERVICES[@]}"; do
    PORT=${SERVICES[$SERVICE]}
    JAR_PATH="$PROJECT_ROOT/$SERVICE/target/$SERVICE-1.0.0-SNAPSHOT.jar"
    LOG_FILE="$PROJECT_ROOT/logs/$SERVICE.log"

    if [ ! -f "$JAR_PATH" ]; then
        echo -e "${YELLOW}⚠ JAR not found for $SERVICE. Skipping...${NC}"
        continue
    fi

    echo -e "${BLUE}Starting ${SERVICE}${NC} (Port: $PORT)"
    nohup java -jar "$JAR_PATH" > "$LOG_FILE" 2>&1 &
    SERVICE_PID=$!
    echo -e "${GREEN}✓${NC} $SERVICE (PID: $SERVICE_PID, Port: $PORT)"
    sleep 2
done

echo ""
echo "================================================================================"
echo -e "${GREEN}✅ All services started!${NC}"
echo "================================================================================"
echo ""
echo "Service ports:"
for SERVICE in "${!SERVICES[@]}"; do
    PORT=${SERVICES[$SERVICE]}
    echo "  - $SERVICE: http://localhost:$PORT"
done
echo ""
echo "Logs directory: $PROJECT_ROOT/logs"
echo ""
echo "To view logs:"
echo "  tail -f logs/aegis-fraud-service.log"
echo ""
echo "To stop all services:"
echo "  ./scripts/stop-all.sh"
echo ""
echo "Health checks:"
for SERVICE in "${!SERVICES[@]}"; do
    PORT=${SERVICES[$SERVICE]}
    echo "  - $SERVICE: curl http://localhost:$PORT/actuator/health"
done
echo ""
echo "================================================================================"

