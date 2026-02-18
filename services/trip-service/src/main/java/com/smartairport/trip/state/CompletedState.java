package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * COMPLETED state — ride is finished.
 * Only allows PAYMENT_FAILED (saga compensation).
 */
public class CompletedState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.COMPLETED; }

    @Override
    public void onEnter(TripContext context) {
        // Ride completed — triggers trip.completed Kafka event (handled by service layer)
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.COMPLETED.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from COMPLETED to " + target);
        }
        context.applyState(target);
    }
}
