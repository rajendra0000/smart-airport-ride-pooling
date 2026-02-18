package com.smartairport.trip.controller;

import com.smartairport.shared.domain.RideStatus;
import com.smartairport.shared.dto.RideRequestDTO;
import com.smartairport.shared.dto.RideResponseDTO;
import com.smartairport.trip.service.TripManagementService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Trip REST Controller — manages ride lifecycle via state machine.
 * <p>
 * Endpoints:
 * <ul>
 *   <li>{@code POST /v1/rides} — Create a new ride (triggers FSM)</li>
 *   <li>{@code PUT /v1/rides/{id}/cancel} — Cancel a ride (validates state)</li>
 *   <li>{@code PUT /v1/rides/{id}/advance} — Advance to next state</li>
 * </ul>
 * <p>
 * <b>PII Security</b>: All responses mask the driver's real phone number.
 */
@RestController
@RequestMapping("/v1/rides")
public class TripController {

    private static final Logger log = LoggerFactory.getLogger(TripController.class);

    private final TripManagementService tripManagementService;

    public TripController(TripManagementService tripManagementService) {
        this.tripManagementService = tripManagementService;
    }

    /**
     * POST /v1/rides — Create a new ride request.
     * Triggers the state machine; ride starts in REQUESTED state.
     */
    @PostMapping
    public ResponseEntity<RideResponseDTO> createRide(
            @Valid @RequestBody RideRequestDTO request) {
        log.info("POST /v1/rides — rider: {}", request.riderName());
        RideResponseDTO response = tripManagementService.createRide(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * PUT /v1/rides/{id}/cancel — Cancel a ride.
     * Validates the current state before allowing cancellation.
     * Returns 409 Conflict if the ride cannot be cancelled (e.g., already completed).
     */
    @PutMapping("/{id}/cancel")
    public ResponseEntity<?> cancelRide(@PathVariable("id") UUID rideId) {
        log.info("PUT /v1/rides/{}/cancel", rideId);
        try {
            RideResponseDTO response = tripManagementService.cancelRide(rideId);
            return ResponseEntity.ok(response);
        } catch (IllegalStateException e) {
            log.warn("Cannot cancel ride {}: {}", rideId, e.getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * PUT /v1/rides/{id}/advance — Advance the ride to the next state.
     * Used by internal services to progress the ride through the FSM.
     */
    @PutMapping("/{id}/advance")
    public ResponseEntity<?> advanceState(
            @PathVariable("id") UUID rideId,
            @RequestParam("status") String targetStatus) {
        log.info("PUT /v1/rides/{}/advance → {}", rideId, targetStatus);
        try {
            RideStatus target = RideStatus.valueOf(targetStatus.toUpperCase());
            RideResponseDTO response = tripManagementService.advanceState(rideId, target);
            return ResponseEntity.ok(response);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}
