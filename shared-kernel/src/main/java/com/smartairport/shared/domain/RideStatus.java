package com.smartairport.shared.domain;

/**
 * Finite State Machine states for a ride lifecycle.
 *
 * Valid transitions:
 * REQUESTED → MATCHING → ASSIGNED → ARRIVED → IN_PROGRESS → COMPLETED
 *                ↓           ↓          ↓
 *            CANCELLED   CANCELLED  CANCELLED
 *
 * Saga compensation:
 * COMPLETED → PAYMENT_FAILED (on payment.failed event)
 */
public enum RideStatus {
    REQUESTED,
    MATCHING,
    ASSIGNED,
    ARRIVED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED,
    PAYMENT_FAILED;

    /**
     * Validates whether a state transition is allowed.
     *
     * @param target The desired next state
     * @return true if the transition from this state to target is valid
     */
    public boolean canTransitionTo(RideStatus target) {
        return switch (this) {
            case REQUESTED   -> target == MATCHING || target == CANCELLED;
            case MATCHING    -> target == ASSIGNED || target == CANCELLED;
            case ASSIGNED    -> target == ARRIVED || target == CANCELLED;
            case ARRIVED     -> target == IN_PROGRESS || target == CANCELLED;
            case IN_PROGRESS -> target == COMPLETED;
            case COMPLETED   -> target == PAYMENT_FAILED;  // saga compensation
            case CANCELLED, PAYMENT_FAILED -> false;  // terminal states
        };
    }
}

