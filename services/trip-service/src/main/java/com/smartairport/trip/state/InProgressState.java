package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * IN_PROGRESS state — ride is actively underway.
 * Legal transitions: COMPLETED only (no cancellation during ride).
 */
public class InProgressState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.IN_PROGRESS; }

    @Override
    public void onEnter(TripContext context) {
        // Ride has started
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.IN_PROGRESS.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from IN_PROGRESS to " + target);
        }
        context.applyState(target);
    }
}
