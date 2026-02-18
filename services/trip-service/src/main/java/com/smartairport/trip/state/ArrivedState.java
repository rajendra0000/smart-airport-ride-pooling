package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * ARRIVED state — driver has arrived at the pickup location.
 * Legal transitions: IN_PROGRESS, CANCELLED.
 */
public class ArrivedState implements TripState {

    private static final Logger log = LoggerFactory.getLogger(ArrivedState.class);

    @Override
    public RideStatus getStatus() { return RideStatus.ARRIVED; }

    @Override
    public void onEnter(TripContext context) {
        log.info("Trip {} — driver arrived at pickup", context.getRideId());
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        if (!RideStatus.ARRIVED.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition from ARRIVED to " + target);
        }

        if (target == RideStatus.CANCELLED) {
            context.setCancellationFeeApplied(true);
            log.info("Trip {} — cancellation fee applied (cancelled after arrival)",
                    context.getRideId());
        }

        context.applyState(target);
    }
}
