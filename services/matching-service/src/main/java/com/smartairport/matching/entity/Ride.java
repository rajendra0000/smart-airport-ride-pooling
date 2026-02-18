package com.smartairport.matching.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * JPA entity mapped to the partitioned {@code rides} table.
 * Uses composite PK (id, created_at) as required by PostgreSQL range partitioning.
 * <p>
 * Pickup/dropoff locations are stored as GEOGRAPHY(POINT,4326) in the DB.
 * The MatchingEngine uses native queries with ST_X/ST_Y to extract lat/lon;
 * this entity does NOT map the geometry columns directly (they are @Transient).
 */
@Entity
@Table(name = "rides")
@IdClass(RideId.class)
public class Ride {

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "rider_name", nullable = false)
    private String riderName;

    @Column(name = "rider_phone")
    private String riderPhone;

    // Pickup coordinates — populated via native query ST_Y/ST_X, NOT mapped to GEOGRAPHY column
    @Transient
    private Double pickupLatitude;

    @Transient
    private Double pickupLongitude;

    // Dropoff coordinates
    @Transient
    private Double dropoffLatitude;

    @Transient
    private Double dropoffLongitude;

    @Column(name = "passengers", nullable = false)
    private int passengers;

    @Column(name = "luggage_tcu", nullable = false)
    private int luggageTcu;

    @Column(name = "service_type", nullable = false)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    private ServiceTypeEnum serviceType = ServiceTypeEnum.STANDARD;

    @Column(name = "status", nullable = false)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    private RideStatusEnum status = RideStatusEnum.REQUESTED;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "fare_amount")
    private BigDecimal fareAmount;

    @Column(name = "surge_multiplier")
    private BigDecimal surgeMultiplier = BigDecimal.ONE;

    @Id
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @PrePersist
    protected void onCreate() {
        updatedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Ride() {}

    // ─── Getters & Setters ───────────────────────────────────

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getRiderName() { return riderName; }
    public void setRiderName(String riderName) { this.riderName = riderName; }

    public String getRiderPhone() { return riderPhone; }
    public void setRiderPhone(String riderPhone) { this.riderPhone = riderPhone; }

    public Double getPickupLatitude() { return pickupLatitude; }
    public void setPickupLatitude(Double pickupLatitude) { this.pickupLatitude = pickupLatitude; }

    public Double getPickupLongitude() { return pickupLongitude; }
    public void setPickupLongitude(Double pickupLongitude) { this.pickupLongitude = pickupLongitude; }

    public Double getDropoffLatitude() { return dropoffLatitude; }
    public void setDropoffLatitude(Double dropoffLatitude) { this.dropoffLatitude = dropoffLatitude; }

    public Double getDropoffLongitude() { return dropoffLongitude; }
    public void setDropoffLongitude(Double dropoffLongitude) { this.dropoffLongitude = dropoffLongitude; }

    public int getPassengers() { return passengers; }
    public void setPassengers(int passengers) { this.passengers = passengers; }

    public int getLuggageTcu() { return luggageTcu; }
    public void setLuggageTcu(int luggageTcu) { this.luggageTcu = luggageTcu; }

    public ServiceTypeEnum getServiceType() { return serviceType; }
    public void setServiceType(ServiceTypeEnum serviceType) { this.serviceType = serviceType; }

    public RideStatusEnum getStatus() { return status; }
    public void setStatus(RideStatusEnum status) { this.status = status; }

    public UUID getVehicleId() { return vehicleId; }
    public void setVehicleId(UUID vehicleId) { this.vehicleId = vehicleId; }

    public BigDecimal getFareAmount() { return fareAmount; }
    public void setFareAmount(BigDecimal fareAmount) { this.fareAmount = fareAmount; }

    public BigDecimal getSurgeMultiplier() { return surgeMultiplier; }
    public void setSurgeMultiplier(BigDecimal surgeMultiplier) { this.surgeMultiplier = surgeMultiplier; }

    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }

    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }

    public OffsetDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(OffsetDateTime completedAt) { this.completedAt = completedAt; }

    /**
     * Mirrors PostgreSQL ride_status enum.
     */
    public enum RideStatusEnum {
        REQUESTED, MATCHING, ASSIGNED, ARRIVED, IN_PROGRESS, COMPLETED, CANCELLED, PAYMENT_FAILED
    }

    /**
     * Mirrors PostgreSQL service_type enum.
     */
    public enum ServiceTypeEnum {
        STANDARD, POOL
    }
}
