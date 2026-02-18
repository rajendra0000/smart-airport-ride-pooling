package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MATCHED/ASSIGNED state — driver has been assigned to the ride.
 * <p>
 * Legal transitions: ARRIVED, CANCELLED.
 * <p>
 * Cancellation from this state triggers a <b>cancellation fee</b>
 * because the driver is already en route.
 */
public class MatchedState implements TripState {

    private static final Logger log = LoggerFactory.getLogger(MatchedState.class);

    @Override
    public RideStatus getStatus() { return RideStatus.ASSIGNED; }

    @Override
    public void onEnter(TripContext context) {
        log.info("Trip {} — driver assigned, matched state active", context.getRideId());
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.ASSIGNED.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from ASSIGNED to " + target);
        }

        // Cancellation fee logic: if cancelling after match, flag for fee
        if (target == RideStatus.CANCELLED) {
            context.setCancellationFeeApplied(true);
            log.info("Trip {} — cancellation fee applied (cancelled after match)",
                    context.getRideId());
        }

        context.applyState(target);
    }
}
