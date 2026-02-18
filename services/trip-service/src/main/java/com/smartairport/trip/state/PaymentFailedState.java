package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;

/**
 * PAYMENT_FAILED state — saga compensation terminal state.
 * Entered when the Payment Service reports a payment failure after trip completion.
 */
public class PaymentFailedState implements TripState {

    @Override
    public RideStatus getStatus() { return RideStatus.PAYMENT_FAILED; }

    @Override
    public void onEnter(TripContext context) {
        // Terminal — saga compensation complete
    }

    @Override
    public void transitionTo(TripContext context, RideStatus target) {
        throw new IllegalStateException("PAYMENT_FAILED is a terminal state — no transitions allowed");
    }
}
