package com.smartairport.matching.engine;

import com.smartairport.matching.repository.RideRepository;
import com.smartairport.matching.repository.VehicleRepository;
import com.smartairport.matching.service.H3GeoService;
import com.smartairport.shared.domain.VehicleCapacity;
import com.smartairport.matching.event.MatchingEventPublisher;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * High-Performance Batched Window Matching Engine.
 * Fixed: Handles Postgres Timestamp conversion safely.
 */
@Component
public class MatchingEngine {

    private static final Logger log = LoggerFactory.getLogger(MatchingEngine.class);
    private static final String LOCK_PREFIX = "lock:driver:";
    private static final double SEARCH_RADIUS_METERS = 5000.0; // 5km

    private final RideRepository rideRepository;
    private final VehicleRepository vehicleRepository;
    private final RedissonClient redissonClient;
    private final H3GeoService h3GeoService;
    private final MatchingEventPublisher eventPublisher;

    @Value("${matching.lock-wait-ms:500}")
    private long lockWaitMs;

    @Value("${matching.lock-lease-ms:500}")
    private long lockLeaseMs;

    @Value("${matching.h3-resolution:9}")
    private int h3Resolution;

    @Value("${matching.k-ring-distance:1}")
    private int kRingDistance;

    public MatchingEngine(RideRepository rideRepository,
                          VehicleRepository vehicleRepository,
                          RedissonClient redissonClient,
                          H3GeoService h3GeoService,
                          MatchingEventPublisher eventPublisher) {
        this.rideRepository = rideRepository;
        this.vehicleRepository = vehicleRepository;
        this.redissonClient = redissonClient;
        this.h3GeoService = h3GeoService;
        this.eventPublisher = eventPublisher;
    }

    @Scheduled(fixedRateString = "${matching.batch-interval-ms:30000}")
    @Transactional
    public void processBatch() {
        long startTime = System.currentTimeMillis();
        log.info("🔄 Matching batch started at {}", OffsetDateTime.now());

        // Step 1: Fetch unassigned requests
        List<Object[]> unassignedRows = rideRepository.findUnassignedRequests();
        if (unassignedRows.isEmpty()) {
            log.info("   No unassigned requests. Batch complete.");
            return;
        }

        log.info("   Found {} unassigned ride request(s)", unassignedRows.size());

        Set<UUID> assignedInBatch = new HashSet<>();
        int matchedCount = 0;

        for (Object[] row : unassignedRows) {
            RideRequest request = parseRideRequest(row);
            if (request == null) continue;

            // Mark as MATCHING
            rideRepository.markAsMatching(request.rideId, request.createdAt);

            // Step 2: H3 geospatial filtering
            long pickupH3 = h3GeoService.latLonToH3(request.pickupLat, request.pickupLon, h3Resolution);

            // Step 3: Query candidates
            List<Object[]> candidateRows = vehicleRepository.findAvailableWithinRadius(
                    request.pickupLon, request.pickupLat, SEARCH_RADIUS_METERS);

            boolean matched = false;
            for (Object[] candidateRow : candidateRows) {
                CandidateVehicle candidate = parseCandidateVehicle(candidateRow);
                if (candidate == null) continue;

                if (assignedInBatch.contains(candidate.vehicleId)) continue;

                if (!canFit(candidate, request)) {
                    continue;
                }

                if (tryAssignWithLock(candidate, request)) {
                    assignedInBatch.add(candidate.vehicleId);
                    matchedCount++;
                    matched = true;
                    break;
                }
            }

            if (!matched) {
                log.warn("   ⚠ No suitable vehicle found for ride {}", request.rideId);
            }
        }

        long elapsed = System.currentTimeMillis() - startTime;
        log.info("✅ Matching batch complete: {}/{} matched in {}ms",
                matchedCount, unassignedRows.size(), elapsed);
    }

    public boolean canFit(CandidateVehicle vehicle, RideRequest request) {
        VehicleCapacity capacity = new VehicleCapacity(vehicle.seats, vehicle.trunkTcu);
        return capacity.canFit(request.passengers, request.luggageTcu);
    }

    private boolean tryAssignWithLock(CandidateVehicle candidate, RideRequest request) {
        String lockKey = LOCK_PREFIX + candidate.vehicleId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            // FIX: Acquired lock, but we need to check ownership in finally block
            if (lock.tryLock(lockWaitMs, lockLeaseMs, TimeUnit.MILLISECONDS)) {
                try {
                    // Double-check capacity (Optimistic Lock)
                    if (!vehicleRepository.hasCapacity(candidate.vehicleId, request.passengers, request.luggageTcu)) {
                        return false;
                    }

                    int updated = rideRepository.assignVehicle(request.rideId, request.createdAt, candidate.vehicleId);

                    if (updated > 0) {
                        vehicleRepository.markUnavailable(candidate.vehicleId);
                        eventPublisher.publishRideMatched(request.rideId, candidate.vehicleId, candidate.driverName);

                        log.info("   ✅ Matched ride {} → vehicle {} (driver: {}, distance: {}m)",
                                request.rideId, candidate.vehicleId, candidate.driverName, Math.round(candidate.distanceMeters));
                        return true;
                    }
                } finally {
                    // CRITICAL FIX: Only unlock if YOU still hold the lock
                    if (lock.isHeldByCurrentThread()) {
                        lock.unlock();
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    // ─── CRITICAL FIX: Helper for Timestamp Conversion ──────────────────

    private OffsetDateTime safeParseDateTime(Object dbValue) {
        if (dbValue == null) return null;
        if (dbValue instanceof java.time.OffsetDateTime) {
            return (java.time.OffsetDateTime) dbValue;
        }
        if (dbValue instanceof java.time.Instant) {
            return ((java.time.Instant) dbValue).atOffset(ZoneOffset.UTC);
        }
        if (dbValue instanceof java.sql.Timestamp) {
            return ((java.sql.Timestamp) dbValue).toInstant().atOffset(ZoneOffset.UTC);
        }
        throw new IllegalArgumentException("Unknown date type: " + dbValue.getClass().getName());
    }

    // ─── Parsers ────────────────────────────────────────────────────────

    RideRequest parseRideRequest(Object[] row) {
        try {
            RideRequest r = new RideRequest();
            r.rideId = (UUID) row[0];
            r.riderName = (String) row[1];
            // Skip phone at row[2] if not needed
            r.passengers = ((Number) row[3]).intValue();
            r.luggageTcu = ((Number) row[4]).intValue();

            // FIX: Use safe parser instead of direct cast
            r.createdAt = safeParseDateTime(row[10]);

            // Assuming your query returns doubles for lat/lon at these indices
            r.pickupLat = ((Number) row[13]).doubleValue();
            r.pickupLon = ((Number) row[14]).doubleValue();
            r.dropoffLat = ((Number) row[15]).doubleValue();
            r.dropoffLon = ((Number) row[16]).doubleValue();
            return r;
        } catch (Exception e) {
            log.error("Failed to parse ride request row: " + e.getMessage(), e);
            return null;
        }
    }

    CandidateVehicle parseCandidateVehicle(Object[] row) {
        try {
            CandidateVehicle v = new CandidateVehicle();
            v.vehicleId = (UUID) row[0];
            v.driverName = (String) row[1];
            v.vehicleType = (String) row[3];
            v.seats = ((Number) row[4]).intValue();
            v.trunkTcu = ((Number) row[5]).intValue();

            // Handle Lat/Lon from PostGIS ST_Distance query
            v.latitude = ((Number) row[10]).doubleValue();
            v.longitude = ((Number) row[11]).doubleValue();
            v.distanceMeters = ((Number) row[12]).doubleValue();
            return v;
        } catch (Exception e) {
            log.error("Failed to parse candidate vehicle row", e);
            return null;
        }
    }

    // ─── DTOs ───────────────────────────────────────────────────────────

    public static class RideRequest {
        public UUID rideId;
        public String riderName;
        public int passengers;
        public int luggageTcu;
        public double pickupLat;
        public double pickupLon;
        public double dropoffLat;
        public double dropoffLon;
        public OffsetDateTime createdAt;
    }

    public static class CandidateVehicle {
        public UUID vehicleId;
        public String driverName;
        public String vehicleType;
        public int seats;
        public int trunkTcu;
        public double latitude;
        public double longitude;
        public double distanceMeters;
    }
}