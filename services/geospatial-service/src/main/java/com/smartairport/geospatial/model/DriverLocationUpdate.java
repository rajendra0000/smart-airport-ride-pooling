package com.smartairport.geospatial.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Driver location update DTO — received from driver mobile apps.
 *
 * @param driverId  UUID of the driver
 * @param latitude  Current latitude (WGS84)
 * @param longitude Current longitude (WGS84)
 * @param bearing   Heading in degrees (0–360, 0=North)
 * @param timestamp Timestamp of the location ping
 */
public record DriverLocationUpdate(
        UUID driverId,
        double latitude,
        double longitude,
        double bearing,
        Instant timestamp
) {}
