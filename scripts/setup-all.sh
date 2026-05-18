#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Complete Setup Script
# Purpose: Initialize everything needed to run the platform
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Complete Setup"
echo "================================================================================"
echo ""
echo "Project Root: $PROJECT_ROOT"
echo "Script Dir: $SCRIPT_DIR"
echo ""

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Check prerequisites
echo -e "${BLUE}[1/6]${NC} Checking prerequisites..."
command -v java >/dev/null 2>&1 || { echo -e "${RED}❌ Java 21+ is required but not installed.${NC}"; exit 1; }
command -v mvn >/dev/null 2>&1 || { echo -e "${RED}❌ Maven is required but not installed.${NC}"; exit 1; }
command -v docker >/dev/null 2>&1 || { echo -e "${RED}❌ Docker is required but not installed.${NC}"; exit 1; }
command -v docker-compose >/dev/null 2>&1 || { echo -e "${RED}❌ Docker Compose is required but not installed.${NC}"; exit 1; }

JAVA_VERSION=$(java -version 2>&1 | grep -oP 'version "\K[^"]*' || true)
echo -e "${GREEN}✓${NC} Java version: $JAVA_VERSION"

MVN_VERSION=$(mvn -v 2>&1 | head -1 || true)
echo -e "${GREEN}✓${NC} Maven: $MVN_VERSION"

DOCKER_VERSION=$(docker --version || true)
echo -e "${GREEN}✓${NC} Docker: $DOCKER_VERSION"

echo ""

# Step 1: Clean old builds
echo -e "${BLUE}[2/6]${NC} Cleaning old builds..."
cd "$PROJECT_ROOT"
mvn clean >/dev/null 2>&1
echo -e "${GREEN}✓${NC} Old builds cleaned"

echo ""

# Step 2: Build all services
echo -e "${BLUE}[3/6]${NC} Building all services (this may take 1-2 minutes)..."
cd "$PROJECT_ROOT"
mvn package -DskipTests -q
echo -e "${GREEN}✓${NC} All services built successfully"

echo ""

# Step 3: Start infrastructure
echo -e "${BLUE}[4/6]${NC} Starting infrastructure (Docker Compose)..."
echo "    Starting: PostgreSQL, Redis, Kafka, Jaeger, MLflow..."
cd "$PROJECT_ROOT"
docker-compose -f compose.yml up -d

# Wait for services to be healthy
echo -e "${YELLOW}    Waiting for services to be healthy (30 seconds)...${NC}"
sleep 30

# Check health
if docker ps | grep -q aegis-postgres; then
    echo -e "${GREEN}✓${NC} PostgreSQL is running"
else
    echo -e "${RED}✗${NC} PostgreSQL failed to start"
    exit 1
fi

if docker ps | grep -q aegis-redis; then
    echo -e "${GREEN}✓${NC} Redis is running"
else
    echo -e "${RED}✗${NC} Redis failed to start"
    exit 1
fi

if docker ps | grep -q aegis-kafka; then
    echo -e "${GREEN}✓${NC} Kafka is running"
else
    echo -e "${RED}✗${NC} Kafka failed to start"
    exit 1
fi

echo ""

# Step 4: Initialize database
echo -e "${BLUE}[5/6]${NC} Initializing database schema..."

# Wait for PostgreSQL to be completely ready
echo -e "${YELLOW}    Waiting for PostgreSQL to accept connections...${NC}"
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

# Load schema
docker exec -i aegis-postgres psql -U aegis -d aegis < "$PROJECT_ROOT/db-scripts/001_init_multitenant_schema.sql"
echo -e "${GREEN}✓${NC} Database schema initialized"

echo ""

# Step 5: Create sample tenants
echo -e "${BLUE}[6/6]${NC} Creating sample tenants..."

TENANTS=("pwc-north-america" "tpt-global" "bny-mellon")
TENANT_NAMES=("PwC North America" "TPT Global Solutions" "BNY Mellon")

for i in "${!TENANTS[@]}"; do
    TENANT_ID="${TENANTS[$i]}"
    TENANT_NAME="${TENANT_NAMES[$i]}"

    docker exec aegis-postgres psql -U aegis -d aegis << EOF
    INSERT INTO tenants (tenant_id, tenant_name, status, created_at, updated_at)
    VALUES ('$TENANT_ID', '$TENANT_NAME', 'ACTIVE', NOW(), NOW())
    ON CONFLICT (tenant_id) DO NOTHING;
EOF
    echo -e "${GREEN}✓${NC} Created tenant: $TENANT_NAME ($TENANT_ID)"
done

echo ""
echo "================================================================================"
echo -e "${GREEN}✅ SETUP COMPLETE!${NC}"
echo "================================================================================"
echo ""
echo "Next steps:"
echo ""
echo "1. Start individual services (open new terminal windows):"
echo "   ./scripts/start-services.sh"
echo ""
echo "2. Or start all services in background:"
echo "   ./scripts/start-all.sh"
echo ""
echo "3. Access web interfaces:"
echo "   - Jaeger:    http://localhost:16686"
echo "   - Kafdrop:   http://localhost:9000"
echo "   - MLflow:    http://localhost:5000"
echo ""
echo "4. Run tests:"
echo "   ./scripts/run-tests.sh"
echo ""
echo "5. View logs:"
echo "   docker-compose -f compose.yml logs -f"
echo ""
echo "6. Stop everything:"
echo "   ./scripts/stop-all.sh"
echo ""
echo "================================================================================"

