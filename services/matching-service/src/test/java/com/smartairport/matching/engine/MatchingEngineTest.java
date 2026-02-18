package com.smartairport.matching.engine;

import com.smartairport.matching.engine.MatchingEngine.CandidateVehicle;
import com.smartairport.matching.engine.MatchingEngine.RideRequest;
import com.smartairport.matching.event.MatchingEventPublisher;
import com.smartairport.matching.repository.RideRepository;
import com.smartairport.matching.repository.VehicleRepository;
import com.smartairport.matching.service.H3GeoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for the Matching Engine.
 * <p>
 * Tests cover:
 * - canFit logic (luggage + seats constraint enforcement)
 * - Batch processing flow with mocked dependencies
 * - Redlock acquisition failure handling
 */
@ExtendWith(MockitoExtension.class)
class MatchingEngineTest {

    @Mock private RideRepository rideRepository;
    @Mock private VehicleRepository vehicleRepository;
    @Mock private RedissonClient redissonClient;
    @Mock private H3GeoService h3GeoService;
    @Mock private MatchingEventPublisher eventPublisher;
    @Mock private RLock mockLock;

    private MatchingEngine matchingEngine;

    @BeforeEach
    void setUp() {
        matchingEngine = new MatchingEngine(
                rideRepository, vehicleRepository,
                redissonClient, h3GeoService, eventPublisher
        );
    }

    // ─── canFit Tests ────────────────────────────────────────

    @Nested
    @DisplayName("canFit — Luggage + Seat Capacity Enforcement")
    class CanFitTests {

        @Test
        @DisplayName("SPEC TEST: 4 Pax + 300 TCU vs Sedan (4 seats, 100 TCU) → MUST FAIL")
        void sedanCannotFitExcessiveLuggage() {
            CandidateVehicle sedan = createVehicle("SEDAN", 4, 100);
            RideRequest request = createRequest(4, 300);

            assertFalse(matchingEngine.canFit(sedan, request),
                    "4 Pax + 300 TCU vs Sedan (4 seats, 100 TCU) MUST fail");
        }

        @Test
        @DisplayName("Sedan fits: 2 Pax + 80 TCU vs Sedan (4 seats, 100 TCU)")
        void sedanCanFitSmallRequest() {
            CandidateVehicle sedan = createVehicle("SEDAN", 4, 100);
            RideRequest request = createRequest(2, 80);

            assertTrue(matchingEngine.canFit(sedan, request));
        }

        @Test
        @DisplayName("SUV fits: 4 Pax + 200 TCU vs SUV (6 seats, 250 TCU)")
        void suvCanFitMediumRequest() {
            CandidateVehicle suv = createVehicle("SUV", 6, 250);
            RideRequest request = createRequest(4, 200);

            assertTrue(matchingEngine.canFit(suv, request));
        }

        @Test
        @DisplayName("SUV fails: 7 Pax + 100 TCU (too many passengers)")
        void suvCannotFitTooManyPassengers() {
            CandidateVehicle suv = createVehicle("SUV", 6, 250);
            RideRequest request = createRequest(7, 100);

            assertFalse(matchingEngine.canFit(suv, request));
        }

        @Test
        @DisplayName("VAN fits: 8 Pax + 300 TCU vs VAN (8 seats, 350 TCU)")
        void vanCanFitLargeRequest() {
            CandidateVehicle van = createVehicle("VAN", 8, 350);
            RideRequest request = createRequest(8, 300);

            assertTrue(matchingEngine.canFit(van, request));
        }

        @Test
        @DisplayName("VAN fails: 2 Pax + 400 TCU (luggage exceeds VAN trunk)")
        void vanCannotFitOverflowLuggage() {
            CandidateVehicle van = createVehicle("VAN", 8, 350);
            RideRequest request = createRequest(2, 400);

            assertFalse(matchingEngine.canFit(van, request));
        }

        @Test
        @DisplayName("Exact capacity match succeeds")
        void exactCapacityMatch() {
            CandidateVehicle sedan = createVehicle("SEDAN", 4, 100);
            RideRequest request = createRequest(4, 100);

            assertTrue(matchingEngine.canFit(sedan, request));
        }

        @Test
        @DisplayName("Zero luggage always fits if seats are sufficient")
        void zeroLuggageFits() {
            CandidateVehicle sedan = createVehicle("SEDAN", 4, 100);
            RideRequest request = createRequest(3, 0);

            assertTrue(matchingEngine.canFit(sedan, request));
        }
    }

    // ─── Batch Processing Tests ──────────────────────────────

    @Nested
    @DisplayName("Batch Processing Flow")
    class BatchProcessingTests {

        @Test
        @DisplayName("Empty batch — no unassigned requests — exits early")
        void emptyBatchExitsEarly() {
            when(rideRepository.findUnassignedRequests()).thenReturn(Collections.emptyList());

            matchingEngine.processBatch();

            verify(rideRepository).findUnassignedRequests();
            verifyNoInteractions(vehicleRepository);
            verifyNoInteractions(redissonClient);
        }

        @Test
        @DisplayName("Successful match — full flow with lock acquisition")
        void successfulMatchWithLock() throws Exception {
            // Setup ride request
            UUID rideId = UUID.randomUUID();
            OffsetDateTime createdAt = OffsetDateTime.now();
            Object[] rideRow = createRideRow(rideId, "TestRider", 2, 80, createdAt,
                    37.6213, -122.379, 37.78, -122.42);
            List<Object[]> rideRows = new ArrayList<>();
            rideRows.add(rideRow);
            when(rideRepository.findUnassignedRequests()).thenReturn(rideRows);
            when(rideRepository.markAsMatching(any(), any())).thenReturn(1);

            // Setup H3
            when(h3GeoService.latLonToH3(anyDouble(), anyDouble(), anyInt())).thenReturn(617700169958293503L);
            when(h3GeoService.getKRing(anyLong(), anyInt())).thenReturn(List.of(617700169958293503L));

            // Setup candidate vehicle
            UUID vehicleId = UUID.randomUUID();
            Object[] vehicleRow = createVehicleRow(vehicleId, "Driver-1", "SEDAN", 4, 100, 37.62, -122.38, 500.0);
            List<Object[]> vehicleRows = new ArrayList<>();
            vehicleRows.add(vehicleRow);
            when(vehicleRepository.findAvailableWithinRadius(anyDouble(), anyDouble(), anyDouble()))
                    .thenReturn(vehicleRows);

            // Setup lock
            when(redissonClient.getLock(anyString())).thenReturn(mockLock);
            when(mockLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            when(vehicleRepository.hasCapacity(eq(vehicleId), eq(2), eq(80))).thenReturn(true);
            when(rideRepository.assignVehicle(eq(rideId), eq(createdAt), eq(vehicleId))).thenReturn(1);

            matchingEngine.processBatch();

            // Verify assignment happened
            verify(vehicleRepository).markUnavailable(vehicleId);
            verify(eventPublisher).publishRideMatched(eq(rideId), eq(vehicleId), eq("Driver-1"));
            verify(mockLock).unlock();
        }

        @Test
        @DisplayName("Lock acquisition failure — driver skipped, not assigned")
        void lockFailureSkipsDriver() throws Exception {
            UUID rideId = UUID.randomUUID();
            OffsetDateTime createdAt = OffsetDateTime.now();
            Object[] rideRow = createRideRow(rideId, "TestRider", 2, 80, createdAt,
                    37.6213, -122.379, 37.78, -122.42);
            List<Object[]> rideRows = new ArrayList<>();
            rideRows.add(rideRow);
            when(rideRepository.findUnassignedRequests()).thenReturn(rideRows);
            when(rideRepository.markAsMatching(any(), any())).thenReturn(1);

            when(h3GeoService.latLonToH3(anyDouble(), anyDouble(), anyInt())).thenReturn(617700169958293503L);
            when(h3GeoService.getKRing(anyLong(), anyInt())).thenReturn(List.of(617700169958293503L));

            UUID vehicleId = UUID.randomUUID();
            Object[] vehicleRow = createVehicleRow(vehicleId, "Driver-1", "SEDAN", 4, 100, 37.62, -122.38, 500.0);
            List<Object[]> vehicleRows = new ArrayList<>();
            vehicleRows.add(vehicleRow);
            when(vehicleRepository.findAvailableWithinRadius(anyDouble(), anyDouble(), anyDouble()))
                    .thenReturn(vehicleRows);

            // Lock FAILS
            when(redissonClient.getLock(anyString())).thenReturn(mockLock);
            when(mockLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(false);

            matchingEngine.processBatch();

            // Driver should NOT be assigned
            verify(vehicleRepository, never()).markUnavailable(any());
            verify(eventPublisher, never()).publishRideMatched(any(), any(), any());
        }

        @Test
        @DisplayName("Capacity check fails in critical section — driver not assigned")
        void capacityCheckFailsInsideLock() throws Exception {
            UUID rideId = UUID.randomUUID();
            OffsetDateTime createdAt = OffsetDateTime.now();
            Object[] rideRow = createRideRow(rideId, "TestRider", 4, 200, createdAt,
                    37.6213, -122.379, 37.78, -122.42);
            List<Object[]> rideRows = new ArrayList<>();
            rideRows.add(rideRow);
            when(rideRepository.findUnassignedRequests()).thenReturn(rideRows);
            when(rideRepository.markAsMatching(any(), any())).thenReturn(1);

            when(h3GeoService.latLonToH3(anyDouble(), anyDouble(), anyInt())).thenReturn(617700169958293503L);
            when(h3GeoService.getKRing(anyLong(), anyInt())).thenReturn(List.of(617700169958293503L));

            // SUV candidate with enough capacity
            UUID vehicleId = UUID.randomUUID();
            Object[] vehicleRow = createVehicleRow(vehicleId, "Driver-1", "SUV", 6, 250, 37.62, -122.38, 500.0);
            List<Object[]> vehicleRows = new ArrayList<>();
            vehicleRows.add(vehicleRow);
            when(vehicleRepository.findAvailableWithinRadius(anyDouble(), anyDouble(), anyDouble()))
                    .thenReturn(vehicleRows);

            when(redissonClient.getLock(anyString())).thenReturn(mockLock);
            when(mockLock.tryLock(anyLong(), anyLong(), any(TimeUnit.class))).thenReturn(true);
            // Double-check FAILS (someone else grabbed the driver)
            when(vehicleRepository.hasCapacity(eq(vehicleId), eq(4), eq(200))).thenReturn(false);

            matchingEngine.processBatch();

            verify(vehicleRepository, never()).markUnavailable(any());
            verify(mockLock).unlock();
        }
    }

    // ─── Helper Methods ──────────────────────────────────────

    private CandidateVehicle createVehicle(String type, int seats, int tcu) {
        CandidateVehicle v = new CandidateVehicle();
        v.vehicleId = UUID.randomUUID();
        v.driverName = "Driver-Test";
        v.vehicleType = type;
        v.seats = seats;
        v.trunkTcu = tcu;
        v.latitude = 37.62;
        v.longitude = -122.38;
        v.distanceMeters = 500.0;
        return v;
    }

    private RideRequest createRequest(int passengers, int luggageTcu) {
        RideRequest r = new RideRequest();
        r.rideId = UUID.randomUUID();
        r.riderName = "Rider-Test";
        r.passengers = passengers;
        r.luggageTcu = luggageTcu;
        r.pickupLat = 37.6213;
        r.pickupLon = -122.379;
        r.dropoffLat = 37.78;
        r.dropoffLon = -122.42;
        r.createdAt = OffsetDateTime.now();
        return r;
    }

    private Object[] createRideRow(UUID id, String name, int pax, int tcu,
                                    OffsetDateTime createdAt,
                                    double pickupLat, double pickupLon,
                                    double dropoffLat, double dropoffLon) {
        // Columns: id, rider_name, rider_phone, passengers, luggage_tcu,
        //          service_type, status, vehicle_id, fare_amount, surge_multiplier,
        //          created_at, updated_at, completed_at,
        //          pickup_lat, pickup_lon, dropoff_lat, dropoff_lon
        return new Object[]{
                id, name, null, pax, tcu,
                "STANDARD", "REQUESTED", null, null, null,
                createdAt, createdAt, null,
                pickupLat, pickupLon, dropoffLat, dropoffLon
        };
    }

    private Object[] createVehicleRow(UUID id, String name, String type,
                                       int seats, int tcu,
                                       double lat, double lon, double distance) {
        // Columns: id, driver_name, license_plate, vehicle_type,
        //          seats, trunk_capacity_tcu, is_available,
        //          last_ping_at, created_at, updated_at,
        //          latitude, longitude, distance_meters
        return new Object[]{
                id, name, "ABC-123", type,
                seats, tcu, true,
                OffsetDateTime.now(), OffsetDateTime.now(), OffsetDateTime.now(),
                lat, lon, distance
        };
    }
}
