# Smart Airport Ride Pooling — Docker Deployment Guide

## Prerequisites
- **Java 21** (JDK)
- **Maven 3.9+**
- **Docker Desktop** (with Docker Compose v2)

## Quick Start (3 Commands)

### Step 1 — Build all modules
```bash
mvn clean install -DskipTests
```
This compiles the `shared-kernel` first (required dependency), then all 6 service JARs.

### Step 2 — Launch the full stack
```bash
docker-compose up --build
```
This starts **10 containers**: PostgreSQL+PostGIS, Redis, Zookeeper, Kafka, Gateway, Trip Service, Matching Service, Pricing Service, Geospatial Service, Realtime Service.

> Wait ~30 seconds for all health checks to pass and services to connect.

### Step 3 — Test via the Gateway

**Health Check:**
```bash
curl http://localhost:8080/actuator/health
```

**Create a Ride (through Gateway → Trip Service):**
```bash
curl -X POST http://localhost:8080/v1/rides \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJ1c2VyLTEiLCJlbWFpbCI6InRlc3RAYWlycG9ydC5jb20iLCJyb2xlIjoiVVNFUiIsImlhdCI6MTcwMDAwMDAwMCwiZXhwIjo5OTk5OTk5OTk5fQ.signature" \
  -d '{
    "riderName": "Test Rider",
    "riderPhone": "+911234567890",
    "pickupLatitude": 28.5530,
    "pickupLongitude": 77.0946,
    "dropoffLatitude": 28.6139,
    "dropoffLongitude": 77.2090,
    "passengers": 2,
    "luggageTcu": 50,
    "serviceType": "STANDARD"
  }'
```

**Swagger UI (Aggregated):**
```
http://localhost:8080/swagger-ui.html
```

## Port Reference

| Service            | Internal Port | External Port |
|--------------------|---------------|---------------|
| Gateway            | 8080          | 8080          |
| Matching Service   | 8081          | 8081          |
| Trip Service       | 8082          | 8082          |
| Pricing Service    | 8083          | 8083          |
| Geospatial Service | 8084          | 8084          |
| Realtime Service   | 8085          | 8085          |
| PostgreSQL+PostGIS | 5432          | 5432          |
| Redis              | 6379          | 6379          |
| Kafka              | 29092 (int)   | 9092 (ext)    |

## Tear Down
```bash
docker-compose down -v
```
The `-v` flag removes the Postgres data volume for a clean reset.

## Troubleshooting

| Issue | Fix |
|-------|-----|
| `shared-kernel` not found | Run `mvn clean install -DskipTests` first |
| Kafka `LEADER_NOT_AVAILABLE` | Transient — auto-resolves in ~5 seconds |
| Postgres `relation does not exist` | `docker-compose down -v` then `docker-compose up --build` |
| Port conflict | Stop local Postgres/Redis/Kafka first |
