package com.smartairport.trip.repository;

import com.smartairport.trip.entity.TripEntity;
import com.smartairport.trip.entity.TripId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for trip/ride lifecycle operations.
 */
@Repository
public interface TripRepository extends JpaRepository<TripEntity, TripId> {

    /**
     * Find a ride by ID (uses native query because of composite PK + partitioning).
     */
    @Query(value = """
            SELECT * FROM rides WHERE id = :rideId
            ORDER BY created_at DESC LIMIT 1
            """, nativeQuery = true)
    Optional<TripEntity> findByRideId(@Param("rideId") UUID rideId);

    /**
     * Update ride status atomically.
     */
    @Modifying
    @Query(value = """
            UPDATE rides SET status = CAST(:status AS ride_status),
                             updated_at = NOW()
            WHERE id = :rideId AND created_at = :createdAt
            """, nativeQuery = true)
    int updateStatus(
            @Param("rideId") UUID rideId,
            @Param("createdAt") OffsetDateTime createdAt,
            @Param("status") String status
    );

    /**
     * Mark ride as completed with completion timestamp.
     */
    @Modifying
    @Query(value = """
            UPDATE rides SET status = 'COMPLETED',
                             completed_at = NOW(),
                             updated_at = NOW()
            WHERE id = :rideId AND created_at = :createdAt
            """, nativeQuery = true)
    int markCompleted(
            @Param("rideId") UUID rideId,
            @Param("createdAt") OffsetDateTime createdAt
    );
}
