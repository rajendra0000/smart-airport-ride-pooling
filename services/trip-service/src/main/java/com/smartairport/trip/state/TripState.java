package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * State Pattern interface for the trip lifecycle FSM.
 * <p>
 * Each concrete state enforces its legal transitions and triggers
 * side effects (e.g., cancellation fees, Kafka events).
 */
public interface TripState {

    /**
     * @return The RideStatus this state represents
     */
    RideStatus getStatus();

    /**
     * Called when the trip enters this state.
     */
    void onEnter(TripContext context);

    /**
     * Attempts to transition to a new state.
     *
     * @param context The trip context
     * @param target  The desired target status
     * @throws IllegalStateException if the transition is not allowed
     */
    void transitionTo(TripContext context, RideStatus target);
}
