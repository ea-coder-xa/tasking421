#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="$SCRIPT_DIR/response a"
BUILD_DIR="$SCRIPT_DIR/build"

usage() {
    echo "Usage: $0 [local|docker]"
    echo "  local   - Compile and run with local JDK (default)"
    echo "  docker  - Build and run inside Docker container"
    exit 1
}

run_local() {
    if ! command -v javac &>/dev/null; then
        echo "Error: javac not found. Install JDK 21+ or use: $0 docker"
        exit 1
    fi

    echo "Compiling..."
    rm -rf "$BUILD_DIR"
    mkdir -p "$BUILD_DIR/com/loadbalancer" "$BUILD_DIR/data"

    javac -d "$BUILD_DIR" "$SRC_DIR"/*.java

    cp "$SRC_DIR/servers.csv" "$BUILD_DIR/data/servers.csv"
    cp "$SRC_DIR/performance_multipliers.csv" "$BUILD_DIR/data/performance_multipliers.csv"

    echo "Running Load Balancer Simulation..."
    cd "$BUILD_DIR"
    java com.loadbalancer.Main
}

run_docker() {
    if ! command -v docker &>/dev/null; then
        echo "Error: docker not found."
        exit 1
    fi

    IMAGE_NAME="loadbalancer-sim"

    echo "Building Docker image..."
    docker build -t "$IMAGE_NAME" -f "$SCRIPT_DIR/Dockerfile" "$SCRIPT_DIR"

    echo "Running in container..."
    docker run -it --rm \
        -v "$SRC_DIR":/app/src \
        "$IMAGE_NAME" \
        bash -c '
            mkdir -p /app/build/data &&
            javac -d /app/build /app/src/*.java &&
            cp /app/src/servers.csv /app/build/data/servers.csv &&
            cp /app/src/performance_multipliers.csv /app/build/data/performance_multipliers.csv &&
            cd /app/build &&
            java com.loadbalancer.Main
        '
}

MODE="${1:-local}"

case "$MODE" in
    local)  run_local ;;
    docker) run_docker ;;
    *)      usage ;;
esac
