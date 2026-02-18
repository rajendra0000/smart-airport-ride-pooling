package com.smartairport.trip.state;

import com.smartairport.shared.domain.RideStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the Trip State Machine (State Pattern).
 * Verifies all legal transitions, illegal transitions, and side effects.
 */
class TripStateTest {

    private TripContext createContext(RideStatus initialStatus) {
        return new TripContext(UUID.randomUUID(), initialStatus);
    }

    // ─── Legal transitions ───────────────────────────────────

    @Nested
    @DisplayName("Legal Transitions")
    class LegalTransitions {

        @Test
        @DisplayName("REQUESTED → MATCHING")
        void requestedToMatching() {
            TripContext ctx = createContext(RideStatus.REQUESTED);
            ctx.transitionTo(RideStatus.MATCHING);
            assertEquals(RideStatus.MATCHING, ctx.getCurrentStatus());
        }

        @Test
        @DisplayName("REQUESTED → CANCELLED")
        void requestedToCancelled() {
            TripContext ctx = createContext(RideStatus.REQUESTED);
            ctx.transitionTo(RideStatus.CANCELLED);
            assertEquals(RideStatus.CANCELLED, ctx.getCurrentStatus());
            assertFalse(ctx.isCancellationFeeApplied());
        }

        @Test
        @DisplayName("MATCHING → ASSIGNED")
        void matchingToAssigned() {
            TripContext ctx = createContext(RideStatus.MATCHING);
            ctx.transitionTo(RideStatus.ASSIGNED);
            assertEquals(RideStatus.ASSIGNED, ctx.getCurrentStatus());
        }

        @Test
        @DisplayName("ASSIGNED → ARRIVED")
        void assignedToArrived() {
            TripContext ctx = createContext(RideStatus.ASSIGNED);
            ctx.transitionTo(RideStatus.ARRIVED);
            assertEquals(RideStatus.ARRIVED, ctx.getCurrentStatus());
        }

        @Test
        @DisplayName("ASSIGNED → CANCELLED (with cancellation fee)")
        void assignedToCancelledWithFee() {
            TripContext ctx = createContext(RideStatus.ASSIGNED);
            ctx.transitionTo(RideStatus.CANCELLED);
            assertEquals(RideStatus.CANCELLED, ctx.getCurrentStatus());
            assertTrue(ctx.isCancellationFeeApplied(),
                    "Cancellation after match should incur a fee");
        }

        @Test
        @DisplayName("ARRIVED → IN_PROGRESS")
        void arrivedToInProgress() {
            TripContext ctx = createContext(RideStatus.ARRIVED);
            ctx.transitionTo(RideStatus.IN_PROGRESS);
            assertEquals(RideStatus.IN_PROGRESS, ctx.getCurrentStatus());
        }

        @Test
        @DisplayName("ARRIVED → CANCELLED (with cancellation fee)")
        void arrivedToCancelledWithFee() {
            TripContext ctx = createContext(RideStatus.ARRIVED);
            ctx.transitionTo(RideStatus.CANCELLED);
            assertEquals(RideStatus.CANCELLED, ctx.getCurrentStatus());
            assertTrue(ctx.isCancellationFeeApplied(),
                    "Cancellation after arrival should incur a fee");
        }

        @Test
        @DisplayName("IN_PROGRESS → COMPLETED")
        void inProgressToCompleted() {
            TripContext ctx = createContext(RideStatus.IN_PROGRESS);
            ctx.transitionTo(RideStatus.COMPLETED);
            assertEquals(RideStatus.COMPLETED, ctx.getCurrentStatus());
        }

        @Test
        @DisplayName("COMPLETED → PAYMENT_FAILED (saga compensation)")
        void completedToPaymentFailed() {
            TripContext ctx = createContext(RideStatus.COMPLETED);
            ctx.transitionTo(RideStatus.PAYMENT_FAILED);
            assertEquals(RideStatus.PAYMENT_FAILED, ctx.getCurrentStatus());
        }
    }

    // ─── Illegal transitions ─────────────────────────────────

    @Nested
    @DisplayName("Illegal Transitions")
    class IllegalTransitions {

        @Test
        @DisplayName("Cannot cancel COMPLETED ride")
        void cannotCancelCompletedRide() {
            TripContext ctx = createContext(RideStatus.COMPLETED);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.CANCELLED));
        }

        @Test
        @DisplayName("Cannot cancel IN_PROGRESS ride")
        void cannotCancelInProgress() {
            TripContext ctx = createContext(RideStatus.IN_PROGRESS);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.CANCELLED));
        }

        @Test
        @DisplayName("Cannot skip ARRIVED: ASSIGNED → IN_PROGRESS is illegal")
        void cannotSkipArrived() {
            TripContext ctx = createContext(RideStatus.ASSIGNED);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.IN_PROGRESS));
        }

        @Test
        @DisplayName("CANCELLED is terminal — no transitions")
        void cancelledIsTerminal() {
            TripContext ctx = createContext(RideStatus.CANCELLED);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.REQUESTED));
        }

        @Test
        @DisplayName("PAYMENT_FAILED is terminal — no transitions")
        void paymentFailedIsTerminal() {
            TripContext ctx = createContext(RideStatus.PAYMENT_FAILED);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.REQUESTED));
        }

        @Test
        @DisplayName("Cannot go backwards: IN_PROGRESS → ASSIGNED")
        void cannotGoBackwards() {
            TripContext ctx = createContext(RideStatus.IN_PROGRESS);
            assertThrows(IllegalStateException.class,
                    () -> ctx.transitionTo(RideStatus.ASSIGNED));
        }
    }

    // ─── Full lifecycle test ─────────────────────────────────

    @Test
    @DisplayName("Full lifecycle: REQUESTED → MATCHING → ASSIGNED → ARRIVED → IN_PROGRESS → COMPLETED")
    void fullLifecycle() {
        TripContext ctx = createContext(RideStatus.REQUESTED);

        ctx.transitionTo(RideStatus.MATCHING);
        assertEquals(RideStatus.MATCHING, ctx.getCurrentStatus());

        ctx.transitionTo(RideStatus.ASSIGNED);
        assertEquals(RideStatus.ASSIGNED, ctx.getCurrentStatus());

        ctx.transitionTo(RideStatus.ARRIVED);
        assertEquals(RideStatus.ARRIVED, ctx.getCurrentStatus());

        ctx.transitionTo(RideStatus.IN_PROGRESS);
        assertEquals(RideStatus.IN_PROGRESS, ctx.getCurrentStatus());

        ctx.transitionTo(RideStatus.COMPLETED);
        assertEquals(RideStatus.COMPLETED, ctx.getCurrentStatus());

        assertFalse(ctx.isCancellationFeeApplied());
    }
}
