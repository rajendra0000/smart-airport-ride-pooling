package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * MATCHING state — the ride request is being processed by the matching engine.
 * Legal transitions: ASSIGNED, CANCELLED.
 */
public class MatchingState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.MATCHING; }

    @Override
    public void onEnter(TripContext context) {
        // Matching engine is processing
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.MATCHING.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from MATCHING to " + target);
        }
        context.applyState(target);
    }
}
