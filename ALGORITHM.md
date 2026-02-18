# Algorithm & Complexity Analysis — Smart Airport Ride Pooling System

## Table of Contents
- [1. Core Algorithm: Batched Window Matching](#1-core-algorithm-batched-window-matching)
- [2. Spatial Indexing: H3 Hexagonal Grid](#2-spatial-indexing-h3-hexagonal-grid)
- [3. Matching Complexity Analysis](#3-matching-complexity-analysis)
- [4. Luggage Constraint: O(1) canFit Check](#4-luggage-constraint-o1-canfit-check)

---

## 1. Core Algorithm: Batched Window Matching

### The Problem

Given $N$ ride requests and $M$ available drivers, find an optimal assignment that minimizes total pickup distance while respecting capacity constraints (seats + luggage).

### Approach: Batched Window vs. Greedy FCFS

| Aspect | Greedy FCFS | Batched Window (Our Choice) |
|---|---|---|
| **Trigger** | Each request matched immediately on arrival | All requests in a 30-second window matched together |
| **Optimality** | Poor — first rider gets the closest driver even if a later rider is much closer | Better — considers all riders simultaneously within the window |
| **Throughput** | $M$ lock acquisitions per second under load | 1 batch cycle every 30s, amortized lock cost |
| **Concurrency** | High contention on popular drivers | Low contention — single batch thread with in-batch dedup |
| **Latency** | 0ms matching delay | Up to 30s delay (configurable via `matching.batch-interval-ms`) |

### Why Batched Window Wins for Airports

Airport ride requests arrive in **bursts** (e.g., 200 passengers from a single flight landing). Greedy FCFS under burst conditions leads to:

1. **Stampede contention**: 200 concurrent lock attempts on the same nearest driver
2. **Suboptimal assignments**: First-in-queue riders grab nearby drivers, forcing later riders to get distant drivers
3. **Lock starvation**: High lock wait times under contention

The batched window **absorbs the burst** and performs a single sort-then-assign, producing a globally better assignment with minimal locking.

### Algorithm Pseudocode

```
EVERY 30 seconds:
    requests ← DB.findAll(status = REQUESTED)         // O(N)
    assignedInBatch ← ∅

    FOR each request IN requests:                       // O(N) iterations
        request.status ← MATCHING

        // Query candidates from DB (PostGIS GIST Index)
        candidates ← DB.findVehicles(
            WHERE ST_DWithin(location, pickup, 5000m)
            AND isAvailable = TRUE
            ORDER BY distance ASC
        )
        FOR each candidate IN candidates:               // O(k) iterations
            IF candidate ∈ assignedInBatch → SKIP
            IF NOT canFit(candidate, request) → SKIP

            // Distributed lock
            IF Redlock.tryLock("lock:driver:" + candidate.id):
                IF DB.recheck(candidate.isAvailable):    // Double-check
                    ASSIGN(request, candidate)
                    assignedInBatch.add(candidate.id)
                    BREAK
                Redlock.unlock()
```

---

## 2. Spatial Indexing: PostGIS GIST Integration
 
 ### The Problem
 
 Naively matching $N$ ride requests against $M$ drivers requires checking every (request, driver) pair:
 
 $$T_{\text{naive}} = O(N \cdot M)$$
 
 For an airport with $N = 200$ requests and $M = 5{,}000$ registered drivers, this is **1,000,000 distance computations** — far too slow for a 300ms target.
 
 ### The Solution: PostGIS R-Tree (GIST) Indexing
 
 We use PostgreSQL's native **GIST (Generalized Search Tree)** index on the `last_location` column, combined with the `GEOGRAPHY` data type for accurate spherical calculations.
 
 #### How It Reduces Search Space
 
 1. **R-Tree Structure**: The GIST index organizes vehicle locations into a hierarchical tree of bounding boxes.
 2. **Pruning**: The `ST_DWithin` query efficiently pruning branches of the tree that are outside the 5km radius.
 3. **Logarithmic Complexity**: Instead of scanning all $M$ drivers, the index traversal is logarithmic.
 
 $$T_{\text{PostGIS}} = O(N \cdot \log M)$$
 
 #### Why not H3 for Matching?
 
 While we support **Uber's H3** (via `H3GeoService`) for analytics and surge pricing heatmaps, for the *core matching loop*, PostGIS's native indexing provides:
 - **Simplicity**: No need to maintain separate H3 buckets in the application layer.
 - **Accuracy**: `ST_DWithin` provides exact geodesic distance filtering, whereas H3 k-rings are approximations.
 - **Speed**: GIST indexes on `GEOGRAPHY` are highly optimized in modern PostgreSQL versions (15+).
 
 > **Implementation Note**: The `VehicleRepository` uses `ST_Distance` for sorting candidates by proximity, ensuring the algorithm always attempts the nearest driver first.

---

## 3. Matching Complexity Analysis

### Per-Batch Breakdown

Let:
- $N$ = number of REQUESTED rides in the batch
- $k$ = average candidate drivers per request (after H3 + PostGIS filtering)
- $L$ = lock acquisition time (bounded by TTL = 500ms)

| Step | Operation | Complexity |
|---|---|---|
| **1. Fetch requests** | `SELECT * FROM rides WHERE status='REQUESTED'` | $O(N)$ — indexed on `status` |
| **1. Fetch requests** | `SELECT * FROM rides WHERE status='REQUESTED'` | $O(N)$ — indexed on `status` |
| **2. PostGIS Query** | `ST_DWithin()` per request with GIST index | $O(N \cdot \log M)$ |
| **5. canFit filtering** | Two integer comparisons per candidate | $O(N \cdot k)$ |
| **6. Sort by distance** | Already sorted by `ORDER BY distance ASC` in SQL | $O(k \log k)$ per request |
| **7. Redlock acquisition** | `SETNX` per assignment | $O(N)$ worst case |
| **8. DB write** | `UPDATE ride, UPDATE vehicle` per match | $O(N)$ |

### Total Time Complexity

### Total Time Complexity
 
 $$T_{\text{batch}} = O(N \cdot \log M + N \cdot k)$$


Since $k \ll M$ (typically $k \leq 50$ vs. $M = 5{,}000$):

$$T_{\text{batch}} \approx O(N \cdot k)$$

### Real-World Performance

| Scenario | $N$ | $k$ | Operations | Estimated Time |
|---|---|---|---|---|
| **Normal** | 10 | 15 | 150 | < 50ms |
| **Flight landing** | 200 | 30 | 6,000 | < 200ms |
| **Peak hour** | 500 | 50 | 25,000 | < 300ms |

> Target SLA: Each batch completes in **< 300ms** (logged in `MatchingEngine.processBatch()`).

### Sorting Strategy

Within the 30-second batch window, candidates are **pre-sorted by distance** in the SQL query (`ORDER BY distance_m ASC`). This means:

1. **No explicit sort** in the Java matching loop — PostgreSQL handles it via the GIST index
2. The first `canFit`-passing candidate is **guaranteed to be the nearest** suitable driver
3. Sort complexity is absorbed into the PostGIS query: $O(k \log k)$ per request, performed by the database query planner

### Locking Strategy Analysis

Within a single batch, the `assignedInBatch` HashSet provides $O(1)$ lookup to skip already-assigned drivers **without needing a lock check**:

```java
if (assignedInBatch.contains(candidate.vehicleId)) continue;  // O(1) HashSet lookup
```

Redlock is only acquired for the **first unassigned, fitting candidate**, making the expected lock acquisitions per batch = $N$ (one per ride), not $N \cdot k$.

---

## 4. Luggage Constraint: O(1) canFit Check

### The Problem

Airport ride-pooling is unique because passengers carry luggage. A vehicle may have empty seats but a full trunk, or vice versa. Both must be checked before assignment.

### The canFit Function

```java
boolean canFit(CandidateVehicle candidate, RideRequest request) {
    return candidate.seats >= request.passengers          // O(1) — integer comparison
        && candidate.trunkTcu >= request.luggageTcu;      // O(1) — integer comparison
}
```

**Time Complexity: $O(1)$** — Two integer comparisons, no loops or data structure lookups.

### Why It's Critical

Without `canFit`, the matching engine would assign a VAN request (8 pax, 300 TCU) to a SEDAN (4 seats, 100 TCU), resulting in:

| Failure Mode | Impact |
|---|---|
| **Passenger overflow** | Safety violation — passengers stand or get refused at pickup |
| **Luggage overflow** | Luggage left at airport — customer rage, refund, lost trust |
| **Silent mismatch** | Driver arrives, can't fit, cancels — rider waits another 30s cycle |

### TCU (Trunk Capacity Unit) Standard

| Vehicle Type | Seats | Trunk TCU | Example Luggage |
|---|---|---|---|
| **SEDAN** | 4 | 100 TCU | 1 large suitcase (70 TCU) + 1 carry-on (30 TCU) |
| **SUV** | 6 | 250 TCU | 3 large suitcases + backpacks |
| **VAN** | 8 | 350 TCU | Family of 6 with full luggage set |

The TCU system normalizes luggage sizes into a single integer, enabling the $O(1)$ comparison. This is enforced at the database level via `CHECK` constraints:

```sql
CONSTRAINT chk_trunk_capacity CHECK (
    (vehicle_type = 'SEDAN' AND trunk_capacity_tcu = 100) OR
    (vehicle_type = 'SUV'   AND trunk_capacity_tcu = 250) OR
    (vehicle_type = 'VAN'   AND trunk_capacity_tcu = 350)
)
```

### Integration in the Matching Pipeline

```
candidates (sorted by distance)
    │
    ▼
┌─────────────────────┐
│ canFit(seats, TCU)?  │ ← O(1) per candidate
│   NO → skip          │
│   YES → try lock     │
└─────────────────────┘
    │
    ▼
Redlock → assign
```

The `canFit` check is performed **before** the expensive Redlock acquisition, serving as a lightweight filter that prevents unnecessary lock contention. In the worst case (no vehicle fits), all $k$ candidates are checked in $O(k)$ with only integer comparisons — no network calls.
