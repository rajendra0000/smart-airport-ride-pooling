#!/bin/bash
# ─────────────────────────────────────────────────────────────
# Run a Spring Boot service with OpenTelemetry Java Agent
# ─────────────────────────────────────────────────────────────
#
# Usage: ./run-with-otel.sh <service-name> <jar-path> [port]
#
# Example:
#   ./run-with-otel.sh matching-service services/matching-service/target/matching-service-1.0.0-SNAPSHOT.jar 8081
#
# Prerequisites:
#   - Download opentelemetry-javaagent-2.1.0.jar to this directory
#   - Jaeger running on localhost:4317 (docker-compose up jaeger)
# ─────────────────────────────────────────────────────────────

SERVICE_NAME="${1:-smart-airport-service}"
JAR_PATH="${2:-app.jar}"
PORT="${3:-8080}"

AGENT_JAR="$(dirname "$0")/opentelemetry-javaagent-2.1.0.jar"
CONFIG_FILE="$(dirname "$0")/otel-agent.properties"

if [ ! -f "$AGENT_JAR" ]; then
    echo "❌ OTel agent not found: $AGENT_JAR"
    echo "   Download from: https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases"
    exit 1
fi

echo "🚀 Starting $SERVICE_NAME on port $PORT with OpenTelemetry..."
echo "   Traces → Jaeger (localhost:4317)"
echo "   Metrics → Prometheus (:9464)"

java \
    -javaagent:"$AGENT_JAR" \
    -Dotel.javaagent.configuration-file="$CONFIG_FILE" \
    -Dotel.service.name="$SERVICE_NAME" \
    -Dserver.port="$PORT" \
    -jar "$JAR_PATH"
