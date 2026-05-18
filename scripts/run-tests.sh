#!/bin/bash

################################################################################
# Aegis Financial Risk Intelligence Platform - Run All Tests
# Purpose: Execute comprehensive test suite for all services
################################################################################

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )"  && pwd )"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "================================================================================"
echo "  Aegis Platform - Running Comprehensive Test Suite"
echo "================================================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# Change to project root
cd "$PROJECT_ROOT"

echo -e "${BLUE}Running tests (this may take 2-3 minutes)...${NC}"
echo ""

# Run Maven tests
if mvn clean test -q; then
    echo ""
    echo "================================================================================"
    echo -e "${GREEN}✅ ALL TESTS PASSED!${NC}"
    echo "================================================================================"
    echo ""

    # Display test summary
    echo -e "${BLUE}Test Summary:${NC}"
    mvn test -q -DskipTests | grep -i "test" || true

else
    echo ""
    echo "================================================================================"
    echo -e "${RED}❌ SOME TESTS FAILED!${NC}"
    echo "================================================================================"
    echo ""
    echo "Review output above for details."
    exit 1
fi

echo ""
echo "To run tests for a specific module:"
echo "  mvn -pl aegis-fraud-service test"
echo ""
echo "To run a specific test class:"
echo "  mvn -pl aegis-fraud-service test -Dtest=FraudServiceTest"
echo ""
echo "To run tests with detailed output:"
echo "  mvn test -X"
echo ""

