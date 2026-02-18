# ─────────────────────────────────────────────
# Shared Actuator & Observability Configuration
# ─────────────────────────────────────────────
# Include this in each service's application.yml or use Spring profiles.
#
# Exposes:
#   - /actuator/health     → Health check (liveness/readiness)
#   - /actuator/prometheus → Prometheus metrics endpoint
#   - /actuator/info       → Service metadata
#
# OTel Java Agent Configuration:
#   The OTel agent is attached via -javaagent JVM flag (see run-with-otel.sh).
#   It automatically instruments:
#     - HTTP requests (Spring Web/WebFlux)
#     - JDBC queries
#     - Redis commands (Lettuce/Jedis)
#     - Kafka producers/consumers
#     - Custom spans via @WithSpan annotation
#
# Add to each service's application.yml:
#
#   management:
#     endpoints:
#       web:
#         exposure:
#           include: health,info,prometheus,metrics
#     endpoint:
#       health:
#         show-details: always
#         probes:
#           enabled: true
#     metrics:
#       tags:
#         application: ${spring.application.name}
#
# Jaeger trace waterfall expected for a ride request:
#
#   Gateway (RateLimitFilter → JwtAuthFilter → IdempotencyFilter)
#     └─ TripService (POST /v1/rides → state machine → DB commit)
#          └─ MatchingService (batch engine → H3 lookup → Redlock → assign)
#               └─ Redis (GEOADD, GET lock, SETNX)
#               └─ PostgreSQL (INSERT ride, UPDATE vehicle)
#          └─ PricingService (strategy resolution → surge lookup → calculate)
#               └─ Redis (GET pricing:surge:{h3})
