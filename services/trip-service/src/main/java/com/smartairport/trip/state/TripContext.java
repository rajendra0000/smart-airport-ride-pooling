package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.UUID;

/**
 * Trip Context — holds the current state and delegates transitions.
 * <p>
 * This is the core of the State Pattern. The context maintains a reference
 * to the current {@link TripState} and delegates all state-specific behavior
 * to it. State transitions are validated by the current state before being applied.
 */
public class TripContext {

    private static final Logger log = LoggerFactory.getLogger(TripContext.class);

    private static final Map<RideStatus, TripState> STATES = Map.of(
            RideStatus.REQUESTED, new RequestedState(),
            RideStatus.MATCHING, new MatchingState(),
            RideStatus.ASSIGNED, new MatchedState(),
            RideStatus.ARRIVED, new ArrivedState(),
            RideStatus.IN_PROGRESS, new InProgressState(),
            RideStatus.COMPLETED, new CompletedState(),
            RideStatus.CANCELLED, new CancelledState(),
            RideStatus.PAYMENT_FAILED, new PaymentFailedState()
    );

    private final UUID rideId;
    private TripState currentState;
    private RideStatus currentStatus;
    private boolean cancellationFeeApplied = false;

    public TripContext(UUID rideId, RideStatus initialStatus) {
        this.rideId = rideId;
        this.currentStatus = initialStatus;
        this.currentState = STATES.get(initialStatus);
    }

    /**
     * Attempts to transition the trip to a new state.
     *
     * @param targetStatus The desired target status
     * @throws IllegalStateException if the transition is not allowed
     */
    public void transitionTo(RideStatus targetStatus) {
        log.info("Trip {} — attempting transition: {} → {}", rideId, currentStatus, targetStatus);
        currentState.transitionTo(this, targetStatus);
    }

    /**
     * Called by TripState implementations to apply the state change.
     * Package-private — only states can call this.
     */
    void applyState(RideStatus newStatus) {
        this.currentStatus = newStatus;
        this.currentState = STATES.get(newStatus);
        if (this.currentState != null) {
            this.currentState.onEnter(this);
        }
        log.info("Trip {} — transitioned to: {}", rideId, newStatus);
    }

    // ─── Getters ─────────────────────────────────────────────

    public UUID getRideId() { return rideId; }
    public RideStatus getCurrentStatus() { return currentStatus; }
    public TripState getCurrentState() { return currentState; }

    public boolean isCancellationFeeApplied() { return cancellationFeeApplied; }
    public void setCancellationFeeApplied(boolean applied) { this.cancellationFeeApplied = applied; }
}
