package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * CANCELLED state — terminal state, no further transitions allowed.
 */
public class CancelledState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.CANCELLED; }

    @Override
    public void onEnter(TripContext context) {
        // Terminal — no-op
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        throw new IllegalStateException("CANCELLED is a terminal state — no transitions allowed");
    }
}
