#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Load Database
# Purpose: Initialize PostgreSQL database schema and sample data
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Database Initialization"
echo "================================================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# Check if PostgreSQL is running
echo -e "${BLUE}Checking PostgreSQL connectivity...${NC}"

if ! docker ps | grep -q aegis-postgres; then
    echo -e "${RED}✗${NC} PostgreSQL container is not running"
    echo ""
    echo "Start the infrastructure first:"
    echo "  docker-compose -f compose.yml up -d"
    exit 1
fi

# Wait for PostgreSQL to be ready
echo -e "${BLUE}Waiting for PostgreSQL to be ready...${NC}"
for i in {1..30}; do
    if docker exec aegis-postgres pg_isready -U aegis -d aegis >/dev/null 2>&1; then
        echo -e "${GREEN}✓${NC} PostgreSQL is ready"
        break
    fi
    if [ $i -eq 30 ]; then
        echo -e "${RED}✗${NC} PostgreSQL did not become ready in time"
        exit 1
    fi
    sleep 1
done

echo ""

# Check if schema file exists
if [ ! -f "$PROJECT_ROOT/db-scripts/001_init_multitenant_schema.sql" ]; then
    echo -e "${RED}✗${NC} Schema file not found: $PROJECT_ROOT/db-scripts/001_init_multitenant_schema.sql"
    exit 1
fi

# Load schema
echo -e "${BLUE}Loading database schema...${NC}"
docker exec -i aegis-postgres psql -U aegis -d aegis < "$PROJECT_ROOT/db-scripts/001_init_multitenant_schema.sql"
echo -e "${GREEN}✓${NC} Database schema loaded"

echo ""

# Create sample tenants
echo -e "${BLUE}Creating sample tenants...${NC}"

TENANTS=(
    "pwc-north-america:PwC North America:ACTIVE"
    "tpt-global:TPT Global Solutions:ACTIVE"
    "bny-mellon:BNY Mellon:ACTIVE"
    "jpmorgan:JPMorgan Chase:ACTIVE"
    "goldman-sachs:Goldman Sachs:ACTIVE"
)

for TENANT_INFO in "${TENANTS[@]}"; do
    IFS=':' read -r TENANT_ID TENANT_NAME STATUS <<< "$TENANT_INFO"

    docker exec aegis-postgres psql -U aegis -d aegis -c \
        "INSERT INTO tenants (tenant_id, tenant_name, status, created_at, updated_at)
         VALUES ('$TENANT_ID', '$TENANT_NAME', '$STATUS', NOW(), NOW())
         ON CONFLICT (tenant_id) DO UPDATE SET updated_at = NOW();"

    echo -e "${GREEN}✓${NC} Created tenant: $TENANT_NAME ($TENANT_ID)"
done

echo ""

# Display database info
echo -e "${BLUE}Database Information:${NC}"
echo ""
echo "Connection String: postgresql://aegis:aegis@localhost:5432/aegis"
echo ""
echo "To connect manually:"
echo "  psql postgresql://aegis@localhost:5432/aegis"
echo ""
echo "List tables:"
echo "  docker exec aegis-postgres psql -U aegis -d aegis -c \"\\dt\""
echo ""
echo "View sample data:"
echo "  docker exec aegis-postgres psql -U aegis -d aegis -c \"SELECT * FROM tenants;\""
echo ""

echo "================================================================================"
echo -e "${GREEN}✅ DATABASE INITIALIZATION COMPLETE!${NC}"
echo "================================================================================"
echo ""

