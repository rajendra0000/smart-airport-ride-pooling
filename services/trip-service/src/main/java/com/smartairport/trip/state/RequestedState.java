package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * REQUESTED state — the initial state when a ride is created.
 * Legal transitions: MATCHING, CANCELLED.
 */
public class RequestedState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.REQUESTED; }

    @Override
    public void onEnter(TripContext context) {
        // No side effects on entry
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.REQUESTED.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from REQUESTED to " + target);
        }
        context.applyState(target);
    }
}
