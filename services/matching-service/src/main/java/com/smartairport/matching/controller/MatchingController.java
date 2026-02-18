package com.smartairport.matching.controller;

import com.smartairport.matching.repository.RideRepository;
import com.smartairport.matching.repository.VehicleRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Matching Service — operational API.
 * <p>
 * The core matching logic runs as a {@code @Scheduled} batch (every 30s).
 * This controller exposes status/diagnostic endpoints.
 */
@RestController
@RequestMapping("/v1/matching")
@Tag(name = "Matching Engine", description = "Ride-driver matching status and diagnostics")
public class MatchingController {

    private final RideRepository rideRepository;
    private final VehicleRepository vehicleRepository;

    public MatchingController(RideRepository rideRepository, VehicleRepository vehicleRepository) {
        this.rideRepository = rideRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @GetMapping("/status")
    @Operation(
            summary = "Get matching engine status",
            description = "Returns the current count of unassigned ride requests and available vehicles."
    )
    public ResponseEntity<Map<String, Object>> getStatus() {
        long pendingRequests = rideRepository.findUnassignedRequests().size();
        long availableVehicles = vehicleRepository.countAvailableVehicles();

        return ResponseEntity.ok(Map.of(
                "service", "matching-engine",
                "pendingRequests", pendingRequests,
                "availableVehicles", availableVehicles,
                "batchIntervalMs", 30000,
                "timestamp", OffsetDateTime.now().toString()
        ));
    }
}
