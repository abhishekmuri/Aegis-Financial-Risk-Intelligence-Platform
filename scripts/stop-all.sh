#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Stop All Services
# Purpose: Stop all running services and infrastructure
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Stopping All Services"
echo "================================================================================"
echo ""

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Stop all Java processes
echo -e "${BLUE}Stopping all microservices...${NC}"
pkill -f "aegis-.*-service.*\.jar" || echo "No services running"
sleep 2
echo -e "${GREEN}✓${NC} Microservices stopped"

echo ""

# Stop Docker containers
echo -e "${BLUE}Stopping Docker containers...${NC}"
cd "$PROJECT_ROOT"
docker-compose -f compose.yml down

echo ""
echo "================================================================================"
echo -e "${GREEN}✅ All services stopped!${NC}"
echo "================================================================================"
echo ""
echo "To view remaining containers:"
echo "  docker ps"
echo ""
echo "To completely remove data volumes (careful!):"
echo "  docker-compose -f compose.yml down -v"
echo ""
echo "================================================================================"

