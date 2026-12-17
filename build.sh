#!/bin/bash

# Enterprise Spring Boot Build Script

set -e

SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
cd "$SCRIPT_DIR"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

# Default values
PROFILE="local"
SKIP_TESTS=false
DOCKER_BUILD=false
K8S_DEPLOY=false

# Parse command line arguments
while [[ $# -gt 0 ]]; do
    case $1 in
        --profile)
            PROFILE="$2"
            shift 2
            ;;
        --skip-tests)
            SKIP_TESTS=true
            shift
            ;;
        --docker)
            DOCKER_BUILD=true
            shift
            ;;
        --k8s)
            K8S_DEPLOY=true
            shift
            ;;
        --help)
            echo "Usage: ./build.sh [OPTIONS]"
            echo "Options:"
            echo "  --profile <profile>  Set Spring profile (default: local)"
            echo "  --skip-tests        Skip running tests"
            echo "  --docker            Build Docker image"
            echo "  --k8s               Deploy to Kubernetes"
            echo "  --help              Show this help message"
            exit 0
            ;;
        *)
            echo -e "${RED}Unknown option: $1${NC}"
            exit 1
            ;;
    esac
done

echo -e "${GREEN}=== Enterprise Spring Boot Build ===${NC}"
echo -e "Profile: ${YELLOW}$PROFILE${NC}"
echo -e "Skip Tests: ${YELLOW}$SKIP_TESTS${NC}"
echo -e "Docker Build: ${YELLOW}$DOCKER_BUILD${NC}"
echo -e "K8s Deploy: ${YELLOW}$K8S_DEPLOY${NC}"
echo ""

# Clean and build
echo -e "${GREEN}Building application...${NC}"
if [ "$SKIP_TESTS" = true ]; then
    mvn clean package -DskipTests
else
    mvn clean package
fi

if [ $? -ne 0 ]; then
    echo -e "${RED}Build failed!${NC}"
    exit 1
fi

echo -e "${GREEN}Build successful!${NC}"

# Docker build
if [ "$DOCKER_BUILD" = true ]; then
    echo -e "${GREEN}Building Docker image...${NC}"
    docker build -t enterprise-springboot:latest .
    
    if [ $? -ne 0 ]; then
        echo -e "${RED}Docker build failed!${NC}"
        exit 1
    fi
    
    echo -e "${GREEN}Docker image built successfully!${NC}"
    
    # Start with docker-compose
    read -p "Start services with docker-compose? (y/n) " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        docker-compose up -d
        echo -e "${GREEN}Services started!${NC}"
        echo "Access the application at: http://localhost:8080"
        echo "Access Grafana at: http://localhost:3000"
        echo "Access Prometheus at: http://localhost:9090"
    fi
fi

# Kubernetes deployment
if [ "$K8S_DEPLOY" = true ]; then
    echo -e "${GREEN}Deploying to Kubernetes...${NC}"
    kubectl apply -f k8s-deployment.yaml
    
    if [ $? -ne 0 ]; then
        echo -e "${RED}Kubernetes deployment failed!${NC}"
        exit 1
    fi
    
    echo -e "${GREEN}Deployed to Kubernetes successfully!${NC}"
    kubectl get pods -n enterprise-app
fi

# Run locally if not Docker or K8s
if [ "$DOCKER_BUILD" = false ] && [ "$K8S_DEPLOY" = false ]; then
    echo -e "${GREEN}Starting application locally...${NC}"
    java -jar target/enterprise-springboot-*.jar --spring.profiles.active=$PROFILE
fi