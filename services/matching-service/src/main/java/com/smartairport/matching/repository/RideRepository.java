package com.smartairport.matching.repository;

import com.smartairport.matching.entity.Ride;
import com.smartairport.matching.entity.RideId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Repository for ride request queries.
 */
@Repository
public interface RideRepository extends JpaRepository<Ride, RideId> {

    /**
     * Fetches all unassigned ride requests (status = REQUESTED).
     * These are the candidates for the next matching batch.
     * * FIX: Replaced '::geometry' with 'CAST(... AS geometry)' to prevent
     * Hibernate from treating the colon as a named parameter.
     */
    @Query(value = """
            SELECT r.id, r.rider_name, r.rider_phone,
                   r.passengers, r.luggage_tcu,
                   r.service_type, r.status, r.vehicle_id,
                   r.fare_amount, r.surge_multiplier,
                   r.created_at, r.updated_at, r.completed_at,
                   ST_Y(CAST(r.pickup_location AS geometry)) AS pickup_lat,
                   ST_X(CAST(r.pickup_location AS geometry)) AS pickup_lon,
                   ST_Y(CAST(r.dropoff_location AS geometry)) AS dropoff_lat,
                   ST_X(CAST(r.dropoff_location AS geometry)) AS dropoff_lon
            FROM rides r
            WHERE r.status = 'REQUESTED'
            ORDER BY r.created_at ASC
            """, nativeQuery = true)
    List<Object[]> findUnassignedRequests();

    /**
     * Assigns a vehicle to a ride and updates the status to ASSIGNED.
     */
    @Modifying
    @Query(value = """
            UPDATE rides
            SET vehicle_id = :vehicleId,
                status = 'ASSIGNED',
                updated_at = NOW()
            WHERE id = :rideId
              AND created_at = :createdAt
              AND status IN ('REQUESTED', 'MATCHING')
            """, nativeQuery = true)
    int assignVehicle(
            @Param("rideId") UUID rideId,
            @Param("createdAt") OffsetDateTime createdAt,
            @Param("vehicleId") UUID vehicleId
    );

    /**
     * Updates ride status to MATCHING during batch processing.
     */
    @Modifying
    @Query(value = """
            UPDATE rides
            SET status = 'MATCHING',
                updated_at = NOW()
            WHERE id = :rideId
              AND created_at = :createdAt
              AND status = 'REQUESTED'
            """, nativeQuery = true)
    int markAsMatching(
            @Param("rideId") UUID rideId,
            @Param("createdAt") OffsetDateTime createdAt
    );
}