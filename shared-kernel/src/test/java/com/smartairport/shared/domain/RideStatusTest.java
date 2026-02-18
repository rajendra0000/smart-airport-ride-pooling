package com.smartairport.shared.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link RideStatus} state machine transitions.
 * Covers the full FSM including ARRIVED state and PAYMENT_FAILED saga compensation.
 */
class RideStatusTest {

    // ─── Legal transitions ───────────────────────────────────

    @Test
    @DisplayName("REQUESTED → MATCHING")
    void requestedToMatching() {
        assertTrue(RideStatus.REQUESTED.canTransitionTo(RideStatus.MATCHING));
    }

    @Test
    @DisplayName("REQUESTED → CANCELLED")
    void requestedToCancelled() {
        assertTrue(RideStatus.REQUESTED.canTransitionTo(RideStatus.CANCELLED));
    }

    @Test
    @DisplayName("MATCHING → ASSIGNED")
    void matchingToAssigned() {
        assertTrue(RideStatus.MATCHING.canTransitionTo(RideStatus.ASSIGNED));
    }

    @Test
    @DisplayName("ASSIGNED → ARRIVED")
    void assignedToArrived() {
        assertTrue(RideStatus.ASSIGNED.canTransitionTo(RideStatus.ARRIVED));
    }

    @Test
    @DisplayName("ASSIGNED → CANCELLED (cancellation fee)")
    void assignedToCancelled() {
        assertTrue(RideStatus.ASSIGNED.canTransitionTo(RideStatus.CANCELLED));
    }

    @Test
    @DisplayName("ARRIVED → IN_PROGRESS")
    void arrivedToInProgress() {
        assertTrue(RideStatus.ARRIVED.canTransitionTo(RideStatus.IN_PROGRESS));
    }

    @Test
    @DisplayName("ARRIVED → CANCELLED")
    void arrivedToCancelled() {
        assertTrue(RideStatus.ARRIVED.canTransitionTo(RideStatus.CANCELLED));
    }

    @Test
    @DisplayName("IN_PROGRESS → COMPLETED")
    void inProgressToCompleted() {
        assertTrue(RideStatus.IN_PROGRESS.canTransitionTo(RideStatus.COMPLETED));
    }

    @Test
    @DisplayName("COMPLETED → PAYMENT_FAILED (saga compensation)")
    void completedToPaymentFailed() {
        assertTrue(RideStatus.COMPLETED.canTransitionTo(RideStatus.PAYMENT_FAILED));
    }

    // ─── Terminal states ─────────────────────────────────────

    @Test
    @DisplayName("CANCELLED is terminal — cannot transition anywhere")
    void cancelledIsTerminal() {
        for (RideStatus target : RideStatus.values()) {
            assertFalse(RideStatus.CANCELLED.canTransitionTo(target),
                    "CANCELLED should not transition to " + target);
        }
    }

    @Test
    @DisplayName("PAYMENT_FAILED is terminal — cannot transition anywhere")
    void paymentFailedIsTerminal() {
        for (RideStatus target : RideStatus.values()) {
            assertFalse(RideStatus.PAYMENT_FAILED.canTransitionTo(target),
                    "PAYMENT_FAILED should not transition to " + target);
        }
    }

    // ─── Illegal transitions ─────────────────────────────────

    @Test
    @DisplayName("Cannot cancel a COMPLETED ride")
    void cannotCancelCompletedRide() {
        assertFalse(RideStatus.COMPLETED.canTransitionTo(RideStatus.CANCELLED));
    }

    @Test
    @DisplayName("Cannot skip states: REQUESTED → IN_PROGRESS is illegal")
    void cannotSkipStates() {
        assertFalse(RideStatus.REQUESTED.canTransitionTo(RideStatus.IN_PROGRESS));
    }

    @Test
    @DisplayName("Cannot go backwards: IN_PROGRESS → ASSIGNED is illegal")
    void cannotGoBackwards() {
        assertFalse(RideStatus.IN_PROGRESS.canTransitionTo(RideStatus.ASSIGNED));
    }

    @Test
    @DisplayName("ASSIGNED cannot skip to IN_PROGRESS (must go through ARRIVED)")
    void assignedCannotSkipToInProgress() {
        assertFalse(RideStatus.ASSIGNED.canTransitionTo(RideStatus.IN_PROGRESS));
    }
}
