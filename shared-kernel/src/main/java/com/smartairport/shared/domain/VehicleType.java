package com.smartairport.shared.domain;

/**
 * Enumeration of vehicle types with strictly enforced capacity constraints.
 * <p>
 * Each type maps to a fixed number of seats and a fixed trunk capacity (TCU).
 * These values are enforced at the database level via CHECK constraints and
 * at the application level via this enum.
 */
public enum VehicleType {

    SEDAN(4, 100),
    SUV(6, 250),
    VAN(8, 350);

    private final int seats;
    private final int trunkCapacityTcu;

    VehicleType(int seats, int trunkCapacityTcu) {
        this.seats = seats;
        this.trunkCapacityTcu = trunkCapacityTcu;
    }

    public int getSeats() {
        return seats;
    }

    public int getTrunkCapacityTcu() {
        return trunkCapacityTcu;
    }

    /**
     * Returns the {@link VehicleCapacity} for this vehicle type.
     */
    public VehicleCapacity toCapacity() {
        return new VehicleCapacity(seats, trunkCapacityTcu);
    }
}
