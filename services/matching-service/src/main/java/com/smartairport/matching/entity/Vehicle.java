package com.smartairport.matching.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * JPA entity mapped to the {@code vehicles} table.
 * <p>
 * Location is stored as GEOGRAPHY(POINT, 4326) in the DB. This entity does NOT
 * map the geography column directly — native queries (ST_X/ST_Y, ST_DWithin)
 * extract lat/lon and distance as @Transient fields.
 */
@Entity
@Table(name = "vehicles")
public class Vehicle {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "driver_name", nullable = false)
    private String driverName;

    @Column(name = "license_plate", nullable = false, unique = true)
    private String licensePlate;

    @Column(name = "vehicle_type", nullable = false)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    private VehicleTypeEnum vehicleType;

    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "trunk_capacity_tcu", nullable = false)
    private int trunkCapacityTcu;

    @Column(name = "is_available", nullable = false)
    private boolean isAvailable = true;

    // Latitude extracted from last_location via native queries
    @Transient
    private Double latitude;

    // Longitude extracted from last_location via native queries
    @Transient
    private Double longitude;

    // Distance in meters — populated by geo-queries
    @Transient
    private Double distanceMeters;

    @Column(name = "last_ping_at")
    private OffsetDateTime lastPingAt;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public Vehicle() {}

    // ─── Getters & Setters ───────────────────────────────────

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }

    public String getLicensePlate() { return licensePlate; }
    public void setLicensePlate(String licensePlate) { this.licensePlate = licensePlate; }

    public VehicleTypeEnum getVehicleType() { return vehicleType; }
    public void setVehicleType(VehicleTypeEnum vehicleType) { this.vehicleType = vehicleType; }

    public int getSeats() { return seats; }
    public void setSeats(int seats) { this.seats = seats; }

    public int getTrunkCapacityTcu() { return trunkCapacityTcu; }
    public void setTrunkCapacityTcu(int trunkCapacityTcu) { this.trunkCapacityTcu = trunkCapacityTcu; }

    public boolean isAvailable() { return isAvailable; }
    public void setAvailable(boolean available) { isAvailable = available; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Double getDistanceMeters() { return distanceMeters; }
    public void setDistanceMeters(Double distanceMeters) { this.distanceMeters = distanceMeters; }

    public OffsetDateTime getLastPingAt() { return lastPingAt; }
    public void setLastPingAt(OffsetDateTime lastPingAt) { this.lastPingAt = lastPingAt; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }

    /**
     * Enum mirroring the PostgreSQL vehicle_type enum.
     */
    public enum VehicleTypeEnum {
        SEDAN, SUV, VAN
    }
}
