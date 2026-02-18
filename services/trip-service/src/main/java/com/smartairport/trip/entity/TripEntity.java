package com.smartairport.trip.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * JPA entity mapped to the partitioned {@code rides} table.
 * Uses composite PK (id, created_at) for PostgreSQL range partitioning.
 * <p>
 * Pickup and dropoff locations are stored as PostGIS GEOGRAPHY(POINT, 4326)
 * and mapped via Hibernate Spatial using JTS {@link Point} objects.
 */
@Entity
@Table(name = "rides")
@IdClass(TripId.class)
public class TripEntity {

    /**
     * Geometry factory configured for WGS84 (SRID 4326).
     */
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), 4326);

    @Id
    private UUID id = UUID.randomUUID();

    @Column(name = "rider_name", nullable = false)
    private String riderName;

    @Column(name = "rider_phone")
    private String riderPhone;

    // ─── PostGIS Geography Columns ───────────────────────────

    @Column(name = "pickup_location", nullable = false, columnDefinition = "geography(Point,4326)")
    private Point pickupLocation;

    @Column(name = "dropoff_location", nullable = false, columnDefinition = "geography(Point,4326)")
    private Point dropoffLocation;

    @Column(name = "passengers", nullable = false)
    private int passengers;

    @Column(name = "luggage_tcu", nullable = false)
    private int luggageTcu;

    @Column(name = "service_type", nullable = false)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM) // <--- Hibernate 6 native support for Postgres Enums
    private ServiceTypeEnum serviceType = ServiceTypeEnum.STANDARD;

    @Column(name = "status", nullable = false)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM) // <--- Apply to status as well
    private StatusEnum status = StatusEnum.REQUESTED;

    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "fare_amount")
    private BigDecimal fareAmount;

    @Column(name = "surge_multiplier")
    private BigDecimal surgeMultiplier = BigDecimal.ONE;

    @Id
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);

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
        updatedAt = OffsetDateTime.now();
    }

    public TripEntity() {}

    // ─── Location Helpers ────────────────────────────────────

    /**
     * Creates a PostGIS-compatible Point from lat/lon coordinates.
     * Note: PostGIS uses (longitude, latitude) order (X=lon, Y=lat).
     */
    public static Point createPoint(double latitude, double longitude) {
        Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(longitude, latitude));
        point.setSRID(4326);
        return point;
    }

    // ─── Getters & Setters ───────────────────────────────────

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getRiderName() { return riderName; }
    public void setRiderName(String riderName) { this.riderName = riderName; }

    public String getRiderPhone() { return riderPhone; }
    public void setRiderPhone(String riderPhone) { this.riderPhone = riderPhone; }

    public Point getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(Point pickupLocation) { this.pickupLocation = pickupLocation; }

    public Point getDropoffLocation() { return dropoffLocation; }
    public void setDropoffLocation(Point dropoffLocation) { this.dropoffLocation = dropoffLocation; }

    /**
     * Convenience: get pickup latitude.
     */
    public double getPickupLatitude() {
        return pickupLocation != null ? pickupLocation.getY() : 0;
    }

    /**
     * Convenience: get pickup longitude.
     */
    public double getPickupLongitude() {
        return pickupLocation != null ? pickupLocation.getX() : 0;
    }

    /**
     * Convenience: get dropoff latitude.
     */
    public double getDropoffLatitude() {
        return dropoffLocation != null ? dropoffLocation.getY() : 0;
    }

    /**
     * Convenience: get dropoff longitude.
     */
    public double getDropoffLongitude() {
        return dropoffLocation != null ? dropoffLocation.getX() : 0;
    }

    public int getPassengers() { return passengers; }
    public void setPassengers(int passengers) { this.passengers = passengers; }

    public int getLuggageTcu() { return luggageTcu; }
    public void setLuggageTcu(int luggageTcu) { this.luggageTcu = luggageTcu; }

    public ServiceTypeEnum getServiceType() { return serviceType; }
    public void setServiceType(ServiceTypeEnum serviceType) { this.serviceType = serviceType; }

    public StatusEnum getStatus() { return status; }
    public void setStatus(StatusEnum status) { this.status = status; }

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

    public enum StatusEnum {
        REQUESTED, MATCHING, ASSIGNED, ARRIVED, IN_PROGRESS, COMPLETED, CANCELLED, PAYMENT_FAILED
    }

    public enum ServiceTypeEnum {
        STANDARD, POOL
    }
}
