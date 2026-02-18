package com.smartairport.trip.service;

import com.smartairport.shared.domain.RideStatus;
import com.smartairport.shared.domain.ServiceType;
import com.smartairport.shared.dto.RideRequestDTO;
import com.smartairport.shared.dto.RideResponseDTO;
import com.smartairport.trip.entity.TripEntity;
import com.smartairport.trip.event.TripEventPublisher;
import com.smartairport.trip.repository.TripRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link TripManagementService}.
 * Focuses on PII masking, cancellation fee logic, and state transitions.
 */
@ExtendWith(MockitoExtension.class)
class TripManagementServiceTest {

    @Mock private TripRepository tripRepository;
    @Mock private TripEventPublisher eventPublisher;

    @InjectMocks
    private TripManagementService tripManagementService;

    private TripEntity createTripEntity(UUID id, TripEntity.StatusEnum status) {
        TripEntity trip = new TripEntity();
        trip.setId(id);
        trip.setRiderName("TestRider");
        trip.setRiderPhone("+1234567890");
        trip.setPassengers(2);
        trip.setLuggageTcu(80);
        trip.setServiceType(TripEntity.ServiceTypeEnum.STANDARD);
        trip.setStatus(status);
        trip.setCreatedAt(OffsetDateTime.now());
        trip.setVehicleId(UUID.randomUUID());
        trip.setFareAmount(new BigDecimal("25.00"));
        trip.setSurgeMultiplier(BigDecimal.ONE);
        return trip;
    }

    // ─── PII Masking ─────────────────────────────────────────

    @Test
    @DisplayName("Response DTO should contain driverProxyId, NEVER real driver phone")
    void piiMasking_driverPhoneNeverExposed() {
        UUID rideId = UUID.randomUUID();
        TripEntity trip = createTripEntity(rideId, TripEntity.StatusEnum.ASSIGNED);

        when(tripRepository.findByRideId(rideId)).thenReturn(Optional.of(trip));
        when(tripRepository.updateStatus(any(), any(), any())).thenReturn(1);

        // Cancel the ride to get a response
        RideResponseDTO response = tripManagementService.cancelRide(rideId);

        // Verify PII masking
        assertNotNull(response.driverProxyId());
        assertTrue(response.driverProxyId().startsWith("DRV-"),
                "Driver proxy ID should start with DRV-");
        // Verify the real phone number is NOT in the response
        assertNotEquals("+1234567890", response.driverProxyId());
    }

    // ─── Cancellation Fee ────────────────────────────────────

    @Test
    @DisplayName("Cancelling ASSIGNED ride publishes event with cancellation fee flag")
    void cancelAssignedRide_cancellationFeeApplied() {
        UUID rideId = UUID.randomUUID();
        TripEntity trip = createTripEntity(rideId, TripEntity.StatusEnum.ASSIGNED);

        when(tripRepository.findByRideId(rideId)).thenReturn(Optional.of(trip));
        when(tripRepository.updateStatus(any(), any(), any())).thenReturn(1);

        tripManagementService.cancelRide(rideId);

        // Verify cancellation fee flag
        verify(eventPublisher).publishTripCancelled(eq(rideId), eq(true));
    }

    @Test
    @DisplayName("Cancelling REQUESTED ride — no cancellation fee")
    void cancelRequestedRide_noCancellationFee() {
        UUID rideId = UUID.randomUUID();
        TripEntity trip = createTripEntity(rideId, TripEntity.StatusEnum.REQUESTED);

        when(tripRepository.findByRideId(rideId)).thenReturn(Optional.of(trip));
        when(tripRepository.updateStatus(any(), any(), any())).thenReturn(1);

        tripManagementService.cancelRide(rideId);

        // No fee for cancelling before match
        verify(eventPublisher).publishTripCancelled(eq(rideId), eq(false));
    }

    // ─── Illegal transitions ─────────────────────────────────

    @Test
    @DisplayName("Cannot cancel a COMPLETED ride — throws IllegalStateException")
    void cannotCancelCompletedRide() {
        UUID rideId = UUID.randomUUID();
        TripEntity trip = createTripEntity(rideId, TripEntity.StatusEnum.COMPLETED);

        when(tripRepository.findByRideId(rideId)).thenReturn(Optional.of(trip));

        assertThrows(IllegalStateException.class,
                () -> tripManagementService.cancelRide(rideId));
    }

    // ─── State advancement ───────────────────────────────────

    @Test
    @DisplayName("Completing a ride publishes trip.completed Kafka event")
    void completingRide_publishesKafkaEvent() {
        UUID rideId = UUID.randomUUID();
        TripEntity trip = createTripEntity(rideId, TripEntity.StatusEnum.IN_PROGRESS);

        when(tripRepository.findByRideId(rideId)).thenReturn(Optional.of(trip));
        when(tripRepository.updateStatus(any(), any(), any())).thenReturn(1);
        when(tripRepository.markCompleted(any(), any())).thenReturn(1);

        tripManagementService.advanceState(rideId, RideStatus.COMPLETED);

        verify(eventPublisher).publishTripCompleted(
                eq(rideId), eq(trip.getVehicleId()), eq("25.00"));
    }
}
