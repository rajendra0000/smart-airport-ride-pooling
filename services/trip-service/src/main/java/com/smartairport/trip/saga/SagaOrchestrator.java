package com.smartairport.trip.saga;

import com.smartairport.trip.entity.TripEntity;
import com.smartairport.trip.repository.TripRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Saga Orchestrator — handles compensating transactions.
 * <p>
 * Listens for {@code payment.failed} events and transitions the ride
 * from COMPLETED → PAYMENT_FAILED as a compensating transaction.
 */
@Component
public class SagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SagaOrchestrator.class);

    private final TripRepository tripRepository;

    public SagaOrchestrator(TripRepository tripRepository) {
        this.tripRepository = tripRepository;
    }

    /**
     * Compensating transaction: on payment failure, marks the ride as PAYMENT_FAILED
     * and notifies the user for manual resolution.
     */
    @KafkaListener(topics = "payment.failed", groupId = "trip-service-saga")
    @Transactional
    public void onPaymentFailed(Map<String, Object> event) {
        String rideIdStr = (String) event.get("rideId");
        UUID rideId = UUID.fromString(rideIdStr);

        log.warn("💳 Payment failed for ride {} — initiating saga compensation", rideId);

        Optional<TripEntity> tripOpt = tripRepository.findByRideId(rideId);
        if (tripOpt.isEmpty()) {
            log.error("   Ride {} not found for saga compensation", rideId);
            return;
        }

        TripEntity trip = tripOpt.get();

        // Only compensate if the ride is in COMPLETED state
        if (trip.getStatus() != TripEntity.StatusEnum.COMPLETED) {
            log.warn("   Ride {} is in {} state, not COMPLETED — skipping compensation",
                    rideId, trip.getStatus());
            return;
        }

        // Compensating transaction: COMPLETED → PAYMENT_FAILED
        int updated = tripRepository.updateStatus(
                trip.getId(), trip.getCreatedAt(), "PAYMENT_FAILED");

        if (updated > 0) {
            log.info("   ✅ Saga compensation complete: ride {} → PAYMENT_FAILED", rideId);
            // TODO: Publish user notification event
        } else {
            log.error("   ❌ Failed to apply saga compensation for ride {}", rideId);
        }
    }
}
