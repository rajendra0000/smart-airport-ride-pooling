package com.smartairport.trip.service;

import com.smartairport.shared.domain.RideStatus;
import com.smartairport.shared.domain.ServiceType;
import com.smartairport.shared.dto.RideRequestDTO;
import com.smartairport.shared.dto.RideResponseDTO;
import com.smartairport.trip.entity.TripEntity;
import com.smartairport.trip.event.TripEventPublisher;
import com.smartairport.trip.repository.TripRepository;
import com.smartairport.trip.state.TripContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Trip Management Service — orchestrates the ride lifecycle using the State Pattern.
 * <p>
 * Delegates state transitions to {@link TripContext}, which enforces FSM rules
 * via concrete {@link com.smartairport.trip.state.TripState} implementations.
 * <p>
 * <b>PII Security</b>: Never returns the driver's real phone number — only a proxy ID.
 */
@Service
public class TripManagementService {

    private static final Logger log = LoggerFactory.getLogger(TripManagementService.class);

    private final TripRepository tripRepository;
    private final TripEventPublisher eventPublisher;

    public TripManagementService(TripRepository tripRepository,
                                  TripEventPublisher eventPublisher) {
        this.tripRepository = tripRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Creates a new ride request and triggers the state machine.
     * Initializes in REQUESTED state, persists, then publishes Kafka event.
     */
    @Transactional
    public RideResponseDTO createRide(RideRequestDTO request) {
        log.info("Creating new ride for rider: {}", request.riderName());

        TripEntity trip = new TripEntity();
        trip.setRiderName(request.riderName());
        trip.setRiderPhone(request.riderPhone());
        trip.setPickupLocation(
                TripEntity.createPoint(request.pickupLatitude(), request.pickupLongitude()));
        trip.setDropoffLocation(
                TripEntity.createPoint(request.dropoffLatitude(), request.dropoffLongitude()));
        trip.setPassengers(request.passengers());
        trip.setLuggageTcu(request.luggageTcu());
        trip.setServiceType(
                request.serviceType() == ServiceType.POOL
                        ? TripEntity.ServiceTypeEnum.POOL
                        : TripEntity.ServiceTypeEnum.STANDARD
        );
        trip.setStatus(TripEntity.StatusEnum.REQUESTED);

        trip = tripRepository.save(trip);
        log.info("Ride created: id={}, status=REQUESTED", trip.getId());

        // Publish ride.requested event → picked up by Matching Service
        eventPublisher.publishRideRequested(
                trip.getId(),
                request.pickupLatitude(),
                request.pickupLongitude(),
                request.passengers(),
                request.luggageTcu(),
                request.serviceType().name()
        );

        return toResponseDTO(trip);
    }

    /**
     * Cancels a ride after validating the state transition.
     * Cancellation from ASSIGNED/ARRIVED state triggers a cancellation fee.
     */
    @Transactional
    public RideResponseDTO cancelRide(UUID rideId) {
        TripEntity trip = tripRepository.findByRideId(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found: " + rideId));

        // Use State Pattern to validate and apply transition
        RideStatus currentStatus = mapToRideStatus(trip.getStatus());
        TripContext context = new TripContext(trip.getId(), currentStatus);
        context.transitionTo(RideStatus.CANCELLED);

        // Apply state change
        trip.setStatus(TripEntity.StatusEnum.CANCELLED);
        tripRepository.updateStatus(trip.getId(), trip.getCreatedAt(), "CANCELLED");

        // Publish cancellation event with fee flag
        eventPublisher.publishTripCancelled(trip.getId(), context.isCancellationFeeApplied());

        log.info("Ride {} cancelled (fee: {})", rideId, context.isCancellationFeeApplied());
        return toResponseDTO(trip);
    }

    /**
     * Advances the trip to the next state.
     */
    @Transactional
    public RideResponseDTO advanceState(UUID rideId, RideStatus targetStatus) {
        TripEntity trip = tripRepository.findByRideId(rideId)
                .orElseThrow(() -> new IllegalArgumentException("Ride not found: " + rideId));

        RideStatus currentStatus = mapToRideStatus(trip.getStatus());
        TripContext context = new TripContext(trip.getId(), currentStatus);
        context.transitionTo(targetStatus);

        trip.setStatus(TripEntity.StatusEnum.valueOf(targetStatus.name()));
        tripRepository.updateStatus(trip.getId(), trip.getCreatedAt(), targetStatus.name());

        // Publish trip.completed event for payment processing
        if (targetStatus == RideStatus.COMPLETED) {
            tripRepository.markCompleted(trip.getId(), trip.getCreatedAt());
            eventPublisher.publishTripCompleted(
                    trip.getId(),
                    trip.getVehicleId(),
                    trip.getFareAmount() != null ? trip.getFareAmount().toString() : "0.00"
            );
        }

        log.info("Ride {} advanced to {}", rideId, targetStatus);
        return toResponseDTO(trip);
    }

    // ─── PII Masking ─────────────────────────────────────────

    /**
     * Converts entity to response DTO with PII masking.
     * <b>NEVER returns the driver's real phone number.</b>
     */
    private RideResponseDTO toResponseDTO(TripEntity trip) {
        // PII masking: proxy ID instead of real driver info
        String driverProxyId = trip.getVehicleId() != null
                ? "DRV-" + trip.getVehicleId().toString().substring(0, 8)
                : null;

        return new RideResponseDTO(
                trip.getId(),
                trip.getRiderName(),
                trip.getPickupLatitude(),
                trip.getPickupLongitude(),
                trip.getDropoffLatitude(),
                trip.getDropoffLongitude(),
                trip.getPassengers(),
                trip.getLuggageTcu(),
                trip.getServiceType() == TripEntity.ServiceTypeEnum.POOL
                        ? ServiceType.POOL : ServiceType.STANDARD,
                RideStatus.valueOf(trip.getStatus().name()),
                trip.getVehicleId(),
                driverProxyId,
                trip.getFareAmount(),
                trip.getSurgeMultiplier(),
                trip.getCreatedAt(),
                trip.getCompletedAt()
        );
    }

    private RideStatus mapToRideStatus(TripEntity.StatusEnum status) {
        return RideStatus.valueOf(status.name());
    }
}
