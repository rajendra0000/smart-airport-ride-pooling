package com.smartairport.matching.repository;

import com.smartairport.matching.entity.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for vehicle queries with PostGIS geospatial support.
 * <p>
 * Uses native SQL with GEOGRAPHY type for spherical distance calculations (meters).
 * FIX: Uses CAST() instead of :: syntax to avoid Hibernate parameter conflicts.
 */
@Repository
public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    /**
     * Finds available vehicles within a given radius (meters) of a point.
     * Uses ST_DWithin on GEOGRAPHY columns for accurate spherical distance.
     *
     * @param longitude    Pickup longitude
     * @param latitude     Pickup latitude
     * @param radiusMeters Search radius in meters
     * @return List of available vehicles within radius, ordered by distance
     */
    @Query(value = """
            SELECT v.id, v.driver_name, v.license_plate, v.vehicle_type,
                   v.seats, v.trunk_capacity_tcu, v.is_available,
                   v.last_ping_at, v.created_at, v.updated_at,
                   ST_Y(CAST(v.last_location AS geometry)) AS latitude,
                   ST_X(CAST(v.last_location AS geometry)) AS longitude,
                   ST_Distance(
                       CAST(v.last_location AS geography), 
                       CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography)
                   ) AS distance_meters
            FROM vehicles v
            WHERE v.is_available = TRUE
              AND v.last_location IS NOT NULL
              AND ST_DWithin(
                  CAST(v.last_location AS geography), 
                  CAST(ST_SetSRID(ST_MakePoint(:lon, :lat), 4326) AS geography), 
                  :radius
              )
            ORDER BY distance_meters ASC
            """, nativeQuery = true)
    List<Object[]> findAvailableWithinRadius(
            @Param("lon") double longitude,
            @Param("lat") double latitude,
            @Param("radius") double radiusMeters
    );

    /**
     * Double-checks that a vehicle still has capacity and is available.
     * Used inside the Redlock critical section for optimistic verification.
     */
    @Query(value = """
            SELECT COUNT(*) > 0
            FROM vehicles v
            WHERE v.id = :vehicleId
              AND v.is_available = TRUE
              AND v.seats >= :pax
              AND v.trunk_capacity_tcu >= :tcu
            """, nativeQuery = true)
    boolean hasCapacity(
            @Param("vehicleId") UUID vehicleId,
            @Param("pax") int pax,
            @Param("tcu") int tcu
    );

    /**
     * Marks a vehicle as unavailable after assignment.
     */
    @Modifying
    @Query("UPDATE Vehicle v SET v.isAvailable = false, v.updatedAt = CURRENT_TIMESTAMP WHERE v.id = :vehicleId")
    void markUnavailable(@Param("vehicleId") UUID vehicleId);

    /**
     * Marks a vehicle as available (e.g., after ride completion or cancellation).
     */
    @Modifying
    @Query("UPDATE Vehicle v SET v.isAvailable = true, v.updatedAt = CURRENT_TIMESTAMP WHERE v.id = :vehicleId")
    void markAvailable(@Param("vehicleId") UUID vehicleId);

    /**
     * Counts the number of currently available vehicles.
     */
    @Query(value = "SELECT COUNT(*) FROM vehicles WHERE is_available = TRUE", nativeQuery = true)
    long countAvailableVehicles();
}