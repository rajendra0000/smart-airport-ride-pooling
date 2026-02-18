# Chaos Engineering Scenarios — Smart Airport Ride Pooling
# ─────────────────────────────────────────────────────────
#
# These scenarios validate system resilience under failure conditions.
# Designed for use with tools like Chaos Mesh, Toxiproxy, or manual testing.
#
# SCENARIO 1: Redis Latency Spike
# ─────────────────────────────────────────────────────────
#
# Objective: Verify that the system degrades gracefully when Redis
# experiences high latency (simulating network partition or overload).
#
# Injection:
#   - Tool: Toxiproxy or `tc netem` on Redis container
#   - Command (using Toxiproxy):
#     toxiproxy-cli toxic add redis-proxy -n latency_spike -t latency \
#       -a latency=2000 -a jitter=500
#   - Alternative (Docker / tc):
#     docker exec smartairport-redis tc qdisc add dev eth0 root netem delay 2000ms 500ms
#
# Duration: 60 seconds during active load test
#
# Expected Behavior:
#   ┌─────────────────────────┬──────────────────────────────────────────────┐
#   │ Component               │ Expected Behavior                            │
#   ├─────────────────────────┼──────────────────────────────────────────────┤
#   │ Rate Limiting           │ Fallback: ALLOW requests (fail-open)         │
#   │ Idempotency Filter      │ Fallback: Process request (skip dedup)       │
#   │ Matching Engine         │ Redlock timeout (500ms) → skip driver        │
#   │ Surge Pricing           │ Return cached/default multiplier (1.0x)      │
#   │ WebSocket Tracking      │ Buffer messages in outbox (Redis List)       │
#   │ API Response            │ Should NOT hang; return within 5s timeout    │
#   └─────────────────────────┴──────────────────────────────────────────────┘
#
# Acceptance Criteria:
#   - No 5xx errors caused by Redis timeouts
#   - API p95 latency < 5000ms (degraded but functional)
#   - No data corruption or duplicate charges
#   - System self-heals when Redis recovers
#
# Verification:
#   1. Start the load test: k6 run load_test.js
#   2. 30 seconds into the test, inject Redis latency
#   3. Observe Grafana dashboard for error rate spike
#   4. Remove the toxic after 60 seconds
#   5. Verify system recovers to normal latency within 30s
#
#
# SCENARIO 2: Kafka Broker Unavailable
# ─────────────────────────────────────────────────────────
#
# Objective: Verify event publishing failures don't crash ride creation.
#
# Injection:
#   docker stop smartairport-kafka
#
# Duration: 30 seconds
#
# Expected Behavior:
#   ┌─────────────────────────┬──────────────────────────────────────────────┐
#   │ Component               │ Expected Behavior                            │
#   ├─────────────────────────┼──────────────────────────────────────────────┤
#   │ Ride Creation           │ Succeeds (DB write is primary)               │
#   │ Event Publishing        │ Fails silently, logged as WARNING            │
#   │ Matching Engine         │ Continues via DB polling (not Kafka)         │
#   │ Driver Location         │ Pings buffered or dropped (fire-and-forget)  │
#   │ WebSocket Updates       │ Paused until Kafka recovers                  │
#   └─────────────────────────┴──────────────────────────────────────────────┘
#
# Acceptance Criteria:
#   - Ride creation does NOT fail
#   - No unhandled exceptions in logs
#   - Events replay after Kafka recovery
#
#
# SCENARIO 3: Database Connection Pool Exhaustion
# ─────────────────────────────────────────────────────────
#
# Objective: Verify behavior when all DB connections are in use.
#
# Injection:
#   - Set HikariCP max pool size to 2
#   - Run load test at 100 RPS
#
# Expected Behavior:
#   - Requests queue briefly, then timeout with 503
#   - No connection leaks after recovery
#   - Circuit breaker opens after threshold
#
# Verification:
#   - Monitor `hikaricp_connections_active` metric in Grafana
#   - Verify connections return to pool after load decrease
