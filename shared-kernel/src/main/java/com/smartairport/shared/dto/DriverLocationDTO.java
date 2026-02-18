package com.smartairport.shared.dto;

/**
 * Data Transfer Object for driver location updates.
 * Used by the geospatial ingestion endpoint (POST /v1/drivers/location).
 */
public record DriverLocationDTO(
        String driverId,
        double latitude,
        double longitude,
        double bearing,
        long timestampEpochMs
) {
}
