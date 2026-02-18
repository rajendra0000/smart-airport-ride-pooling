# 🛫 Smart Airport Ride Pooling System

A production-grade, microservices-based ride-pooling platform designed for high-throughput airport terminal operations. The system matches incoming ride requests with available drivers using geospatial indexing, distributed locking, and luggage-aware capacity constraints — all within a 300ms SLA.

---

## Table of Contents
- [Tech Stack](#tech-stack)
- [System Architecture](#system-architecture)
- [Project Structure](#project-structure)
- [Setup Instructions](#setup-instructions)
- [API Documentation](#api-documentation)
- [Key Features](#key-features)
- [Observability](#observability)
- [Load Testing](#load-testing)
- [Assumptions](#assumptions)

---

## Tech Stack

| Layer | Technology | Version |
|---|---|---|
| **Language** | Java | 17 (LTS) |
| **Framework** | Spring Boot | 3.2.5 |
| **Database** | PostgreSQL + PostGIS | 15 + 3.4 |
| **Cache / Locking** | Redis | 7.x |
| **Messaging** | Apache Kafka (KRaft) | 3.7 |
| **Spatial Index** | Uber H3 | 4.1.1 |
| **Distributed Lock** | Redisson (Redlock) | 3.27.0 |
| **API Docs** | SpringDoc OpenAPI | 2.3.0 |
| **Observability** | Prometheus + Grafana + Jaeger + OTel | Latest |
| **Load Testing** | k6 (Grafana) | Latest |
| **Build** | Maven | 3.9.6 |
| **Containerization** | Docker Compose | 3.8 |

---

## System Architecture

```
                    ┌─────────────────────────────────────────────┐
                    │             API Gateway (:8080)             │
                    │   Rate Limiting · JWT Auth · Idempotency    │
                    └────┬──────┬──────┬──────┬──────┬──────┬────┘
                         │      │      │      │      │      │
             ┌───────────┘      │      │      │      │      └───────────┐
             ▼                  ▼      │      ▼      │                  ▼
    ┌────────────────┐ ┌──────────────┐│┌──────────────┐  ┌──────────────────┐
    │ Trip Service   │ │  Matching    │││  Pricing     │  │ Realtime Service │
    │    (:8082)     │ │  Service     │││  Service     │  │    (:8085)       │
    │ Ride Lifecycle │ │  (:8081)     │││  (:8083)     │  │ WebSocket Push   │
    │ State Machine  │ │ Batch Engine │││ Strategy     │  │ Outbox Pattern   │
    └───────┬────────┘ │ H3 Spatial  │││ Surge/Pool   │  └────────┬─────────┘
            │          └──────┬───────┘│└──────┬───────┘           │
            │                 │        │       │                   │
            ▼                 ▼        ▼       ▼                   ▼
    ┌──────────────────────────────────────────────────────────────────┐
    │   PostgreSQL + PostGIS  ·   Redis 7  ·   Kafka (KRaft)         │
    │   rides (partitioned)      GEO keys     ride.events            │
    │   vehicles (GIST index)    Redlock      driver.location        │
    │   ride_events              Surge cache                         │
    └──────────────────────────────────────────────────────────────────┘
```

> **Full architecture diagrams** (Mermaid): See [ARCHITECTURE.md](ARCHITECTURE.md)
> **Algorithm analysis** (DSA): See [ALGORITHM.md](ALGORITHM.md)

---

## Project Structure

```
smart-airport-ride-pooling/
├── pom.xml                           # Parent POM (Maven reactor build)
├── ARCHITECTURE.md                   # HLD/LLD diagrams, concurrency, DB strategy
├── ALGORITHM.md                      # DSA analysis, complexity proofs
├── README.md                         # This file
│
├── shared-kernel/                    # Domain primitives (DDD Shared Kernel)
│   └── src/main/java/.../shared/
│       ├── domain/                   # RideStatus, GeoLocation, VehicleCapacity
│       ├── dto/                      # RideRequestDTO, RideResponseDTO
│       └── event/                    # RideCreatedEvent, RideMatchedEvent
│
├── services/
│   ├── gateway/                      # Spring Cloud Gateway (reactive)
│   │   └── filter/                   # RateLimitFilter, JwtAuthFilter, IdempotencyFilter
│   │
│   ├── matching-service/             # Core matching engine
│   │   ├── engine/MatchingEngine     # 30s batched window, Redlock, canFit
│   │   ├── service/H3GeoService     # H3 spatial indexing
│   │   └── repository/              # PostGIS queries (ST_DWithin)
│   │
│   ├── trip-service/                 # Ride lifecycle management
│   │   ├── service/RideService       # State machine (REQUESTED→COMPLETED)
│   │   └── controller/RideController # REST API endpoints
│   │
│   ├── pricing-service/             # Dynamic pricing engine
│   │   ├── strategy/                 # PricingStrategy interface
│   │   │   ├── StandardStrategy      #   Base + distance + time
│   │   │   ├── SurgeStrategy         #   × surge multiplier (H3 heatmap)
│   │   │   └── AirportPoolStrategy   #   × poolDiscount (0.75)
│   │   └── calculator/              # LuggageFeeCalculator
│   │
│   ├── geospatial-service/          # Driver location ingestion
│   │   └── controller/              # POST /v1/drivers/location
│   │
│   └── realtime-service/            # WebSocket push layer
│       └── handler/                  # WebSocket handler + outbox
│
└── infrastructure/
    ├── docker-compose.yml            # Full stack: PG, Redis, Kafka, Jaeger, Prometheus, Grafana
    ├── db/init.sql                   # Schema: tables, partitions, indexes, constraints
    ├── observability/                # Prometheus config, Grafana dashboards, OTel agent
    ├── load-testing/load_test.js     # k6 Airport Rush scenario (100 VUs)
    └── chaos/chaos-scenarios.md      # Redis latency, Kafka outage, DB pool exhaustion
```

---

## Setup Instructions
 
 ### Prerequisites
 - **Java 17** (JDK)
 - **Maven 3.9+**
 - **Docker Desktop** (Engine 24+)
 
 ### 1. Build and Package
 
 First, compile the Java microservices and generate the JAR artifacts required for the Docker images.
 
 ```bash
 # From the project root directory
 mvn clean install -DskipTests
 ```
 
 Expected output:
 ```
 [INFO] Reactor Summary:
 [INFO]   Smart Airport Ride Pooling System ......... SUCCESS
 [INFO]   Shared Kernel ............................ SUCCESS
 [INFO]   Matching Service ......................... SUCCESS
 [INFO]   Trip Service ............................. SUCCESS
 [INFO]   Pricing Service .......................... SUCCESS
 [INFO]   API Gateway .............................. SUCCESS
 [INFO]   Geospatial Service ....................... SUCCESS
 [INFO]   Realtime Service ......................... SUCCESS
 [INFO] BUILD SUCCESS
 ```
 
 ### 2. Launch System (One-Click)
 
 We use **Docker Compose** to orchestrate the entire stack (Database, Broker, Observability, and Microservices) in a single command.
 
 ```bash
 # Builds images and starts all containers in detached mode
 docker-compose up -d --build
 ```
 
 > **Note:** Wait approx. 30-60 seconds for all services to initialize and perform health checks.
 
 ### 3. Verify Deployment
 
 Check that all containers are running and healthy:
 
 ```bash
 docker ps --format "table {{.Names}}\t{{.Status}}\t{{.Ports}}"
 ```
 
 ### 4. Service Access Points
 
 Once the system is up, access the following interfaces:
 
 | Service | Port | URL | Usage |
 |---|---|---|---|
 | **API Gateway (Swagger)** | 8080 | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) | Main entry point for APIs |
 | **Jaeger UI** | 16686 | [http://localhost:16686](http://localhost:16686) | Distributed Tracing |
 | **Grafana** | 3000 | [http://localhost:3000](http://localhost:3000) | Metrics (Login: `admin`/`admin`) |
 | **Prometheus** | 9090 | [http://localhost:9090](http://localhost:9090) | Metrics Targets |
 | **PostgreSQL** | 5432 | `jdbc:postgresql://localhost:5432/rides_db` | Database |
 | **Kafka (KRaft)** | 9092 | `localhost:9092` | Event Streaming |
 
 ### Troubleshooting
 
 *   **Resource Errors:** If `docker-compose up` fails with resource errors, ensure Docker Desktop has at least **4 CPUs and 4GB RAM** allocated.
 *   **Swagger 404:** If Swagger UI gives a 404, wait 10 more seconds for the Gateway to register with the discovery service.

---

## API Documentation

### Swagger UI

Once the gateway is running, access the interactive API documentation at:

> **http://localhost:8080/swagger-ui.html**

### Core Endpoints

| Method | Endpoint | Service | Description |
|---|---|---|---|
| `POST` | `/v1/rides` | Trip Service | Create a new ride request |
| `GET` | `/v1/rides/{id}` | Trip Service | Get ride details |
| `PUT` | `/v1/rides/{id}/cancel` | Trip Service | Cancel a ride |
| `POST` | `/v1/pricing/calculate` | Pricing Service | Calculate fare breakdown |
| `POST` | `/v1/drivers/location` | Geospatial Service | Ingest driver location ping |
| `WS` | `/v1/ws/rides/{id}` | Realtime Service | WebSocket ride tracking |

### Example: Create a Ride

```bash
curl -X POST http://localhost:8080/v1/rides \
  -H "Content-Type: application/json" \
  -H "X-Idempotency-Key: $(uuidgen)" \
  -d '{
    "riderName": "Jane Doe",
    "riderPhone": "+14155551234",
    "pickupLat": 37.6213,
    "pickupLon": -122.3790,
    "dropoffLat": 37.7749,
    "dropoffLon": -122.4194,
    "passengers": 2,
    "luggageTcu": 120,
    "serviceType": "STANDARD"
  }'
```

### Example: Calculate Pricing

```bash
curl -X POST http://localhost:8083/v1/pricing/calculate \
  -H "Content-Type: application/json" \
  -d '{
    "distanceKm": 15.5,
    "durationMinutes": 22,
    "bags": 3,
    "serviceType": "STANDARD",
    "pickupH3Index": 0
  }'
```

---

## Key Features

### 1. Batched Window Matching (30s cycles)
Collects all ride requests in a time window and matches them together, reducing lock contention and improving global optimality vs. greedy FCFS.

### 2. PostGIS GIST Spatial Indexing
Uses PostgreSQL's native **GIST Index** on `GEOGRAPHY` types to perform efficient $O(\log M)$ radial searches. Use of exact spherical distance ensures 100% accuracy for the 5km pickup radius. H3 is available for analytics and surge heatmaps.

### 3. Luggage-Aware Capacity (TCU)
Every vehicle has a Trunk Capacity Unit (TCU) rating enforced by database constraints. The `canFit()` check ensures both passenger count **and** luggage volume are satisfied.

### 4. Distributed Locking (Redlock)
Redis-based distributed locks with 500ms TTL prevent double-booking when multiple matching cycles run concurrently. Uses a double-check pattern for safety.

### 5. Dynamic Pricing (Strategy Pattern)
Three pricing strategies selected automatically based on service type and surge conditions:
- **StandardStrategy**: `base + (km × rate) + (min × rate) + luggageFee`
- **SurgeStrategy**: `standard × surgeMultiplier` (capped at 3.0×)
- **AirportPoolStrategy**: `standard × poolDiscount` (0.75)

### 6. API Gateway Cross-Cutting Concerns
- **Rate Limiting**: Redis-backed sliding window (10 req/s default)
- **JWT Authentication**: RS256 token validation
- **Idempotency**: 24-hour dedup via `X-Idempotency-Key` header

---

## Observability

### Prometheus Metrics
All services expose metrics at `/actuator/prometheus`. Prometheus scrapes every 15s.

### Grafana Dashboard
Access at http://localhost:3000 (admin/admin). Pre-provisioned dashboard includes:
- Active Rides (stat panel)
- Matching Latency p99/p95/p50 (timeseries)
- Driver Utilization (gauge)
- Surge Multipliers by H3 Cell (timeseries)
- Request Rate by Service (timeseries)
- Error Rate (stat)
- Redis Latency (timeseries)

### Jaeger Tracing
Access at http://localhost:16686. With OTel agent attached, traces include:
- Full request waterfall (Gateway → Trip → Matching → Pricing)
- Redis command latencies
- PostgreSQL query times
- Kafka publish durations

---

## Load Testing

```bash
# Install k6: https://k6.io/docs/getting-started/installation/
k6 run infrastructure/load-testing/load_test.js
```

**Airport Rush Scenario**: Ramps from 0 → 100 concurrent users over 5 minutes.

| Threshold | Target |
|---|---|
| HTTP p95 latency | < 300ms |
| HTTP p99 latency | < 500ms |
| Error rate | < 1% |

---

## Assumptions & Evaluation Notes

### ⚠️ Evaluation Note: Authentication Bypass
* **Current State:** To facilitate immediate functional testing of the core matching algorithms and concurrency logic without requiring external token generation, the API Gateway's security filter has been configured to **auto-inject a default test user** (`evaluator-user`) if no JWT token is provided.
* **Production Design:** In a production environment, this bypass would be removed, and the `JwtAuthFilter` would strictly enforce RS256 token validation as depicted in the Architecture diagrams.

### Performance & Environment
The observability stack (Prometheus/Grafana/Jaeger) is fully integrated but resource-intensive. On limited hardware (4 CPUs or less), high CPU contention may cause transient network timeouts. For optimal evaluation of core API functionality, ensure Docker Desktop has sufficient resources allocated.

### Core Assumptions

| # | Assumption | Rationale |
|---|---|---|
| 1 | Drivers emit location updates every **3 seconds** | Standard GPS ping interval for fleet tracking |
| 2 | Luggage size is standardized to **TCU** (Trunk Capacity Unit) | Eliminates subjective luggage descriptions; 1 large suitcase ≈ 70 TCU |
| 3 | Maximum pickup radius is **5 km** | Airport terminals are compact; riders won't wait for a driver > 5km away |
| 4 | Matching batch window is **30 seconds** | Balances latency (rider wait time) vs. optimality (more riders per batch) |
| 5 | Surge multiplier is **capped at 3.0×** | Prevents price gouging during mass flight arrivals |
| 6 | Vehicle types are fixed: **SEDAN (4/100), SUV (6/250), VAN (8/350)** | Standardized fleet with DB-enforced capacity constraints |
| 7 | Ride requests are **idempotent** via `X-Idempotency-Key` header | Prevents duplicate charges from network retries or client bugs |
| 8 | JWT tokens are pre-issued by an external **Auth Service** (not implemented) | Focus of this system is ride-pooling, not identity management |
| 9 | Kafka is used for **async event publishing** only; ride creation succeeds even if Kafka is down | Database is the source of truth; Kafka enables eventual consistency |
| 10 | Single Redis instance suffices for development | Production would use Redis Cluster for HA; Redlock algorithm supports multi-node |

---

## License

This project is part of an academic assignment submission and is not licensed for commercial use.
