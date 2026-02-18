package com.smartairport.shared.domain;

import jakarta.validation.constraints.Min;

/**
 * Value object encapsulating vehicle capacity constraints.
 *
 * @param pax Maximum number of passengers the vehicle can carry
 * @param tcu Trunk Capacity Units — the maximum luggage volume
 */
public record VehicleCapacity(
        @Min(value = 1, message = "Passenger capacity must be at least 1")
        int pax,

        @Min(value = 0, message = "Trunk capacity (TCU) must be non-negative")
        int tcu
) {
    /**
     * Checks whether this vehicle capacity can accommodate the given demand.
     *
     * @param requiredPax  Number of passengers requesting the ride
     * @param requiredTcu  Total luggage volume in TCU
     * @return true if both seat and trunk capacity are sufficient
     */
    public boolean canFit(int requiredPax, int requiredTcu) {
        return this.pax >= requiredPax && this.tcu >= requiredTcu;
    }
}
