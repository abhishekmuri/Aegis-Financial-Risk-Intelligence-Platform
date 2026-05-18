#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Start Services Interactively
# Purpose: Start services one by one for interactive debugging
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Start Services (Interactive Mode)"
echo "================================================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
RED='\033[0;31m'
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

echo "Available services:"
echo ""
COUNT=1
for SERVICE in "${!SERVICES[@]}"; do
    PORT=${SERVICES[$SERVICE]}
    echo "$COUNT. $SERVICE (Port: $PORT)"
    COUNT=$((COUNT + 1))
done
echo ""
echo "0. Exit"
echo ""

# Function to start a service
start_service() {
    local SERVICE=$1
    local PORT=${SERVICES[$SERVICE]}

    if [ ! -d "$PROJECT_ROOT/$SERVICE" ]; then
        echo -e "${RED}✗${NC} Service directory not found: $SERVICE"
        return 1
    fi

    echo ""
    echo -e "${BLUE}Starting $SERVICE (Port: $PORT)...${NC}"
    echo "Press Ctrl+C to stop this service"
    echo ""

    MAVEN_OPTS="-Xms512m -Xmx1024m" \
    AEGIS_PORT="$PORT" \
    mvn -pl "$SERVICE" spring-boot:run -q
}

# Interactive menu
while true; do
    echo ""
    echo -n "Select service to start (0-10): "
    read -r CHOICE

    case $CHOICE in
        0)
            echo -e "${GREEN}Goodbye!${NC}"
            exit 0
            ;;
        1)
            start_service "aegis-api-gateway"
            ;;
        2)
            start_service "aegis-ingestion-service"
            ;;
        3)
            start_service "aegis-feature-service"
            ;;
        4)
            start_service "aegis-fraud-service"
            ;;
        5)
            start_service "aegis-decision-service"
            ;;
        6)
            start_service "aegis-risk-service"
            ;;
        7)
            start_service "aegis-stress-service"
            ;;
        8)
            start_service "aegis-alert-service"
            ;;
        9)
            start_service "aegis-case-service"
            ;;
        10)
            start_service "aegis-model-service"
            ;;
        *)
            echo -e "${RED}Invalid choice. Please try again.${NC}"
            ;;
    esac
done

