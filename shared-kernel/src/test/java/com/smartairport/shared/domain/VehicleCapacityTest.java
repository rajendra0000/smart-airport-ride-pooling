package com.smartairport.shared.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link VehicleCapacity} and {@link VehicleType} canFit logic.
 * Validates the luggage-aware matching constraint.
 */
class VehicleCapacityTest {

    @Test
    @DisplayName("Sedan can fit 2 passengers with 80 TCU luggage")
    void sedanCanFitSmallRequest() {
        VehicleCapacity sedan = VehicleType.SEDAN.toCapacity(); // 4 pax, 100 TCU
        assertTrue(sedan.canFit(2, 80));
    }

    @Test
    @DisplayName("Sedan CANNOT fit 4 passengers with 300 TCU — MUST FAIL (spec requirement)")
    void sedanCannotFitExcessiveLuggage() {
        VehicleCapacity sedan = VehicleType.SEDAN.toCapacity(); // 4 pax, 100 TCU
        assertFalse(sedan.canFit(4, 300),
                "4 Pax + 300 TCU vs Sedan (4 seats, 100 TCU) must fail");
    }

    @Test
    @DisplayName("SUV can fit 4 passengers with 200 TCU")
    void suvCanFitMediumRequest() {
        VehicleCapacity suv = VehicleType.SUV.toCapacity(); // 6 pax, 250 TCU
        assertTrue(suv.canFit(4, 200));
    }

    @Test
    @DisplayName("SUV CANNOT fit 7 passengers regardless of luggage")
    void suvCannotFitTooManyPassengers() {
        VehicleCapacity suv = VehicleType.SUV.toCapacity();
        assertFalse(suv.canFit(7, 0));
    }

    @Test
    @DisplayName("VAN can fit 8 passengers with 300 TCU")
    void vanCanFitLargeRequest() {
        VehicleCapacity van = VehicleType.VAN.toCapacity(); // 8 pax, 350 TCU
        assertTrue(van.canFit(8, 300));
    }

    @Test
    @DisplayName("VAN CANNOT fit 350+ TCU luggage")
    void vanCannotFitOverflow() {
        VehicleCapacity van = VehicleType.VAN.toCapacity();
        assertFalse(van.canFit(2, 400));
    }

    @Test
    @DisplayName("Exact capacity match should succeed")
    void exactCapacityMatch() {
        VehicleCapacity sedan = VehicleType.SEDAN.toCapacity();
        assertTrue(sedan.canFit(4, 100));
    }
}
