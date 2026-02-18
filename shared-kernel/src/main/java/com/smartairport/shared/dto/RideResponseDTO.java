package com.smartairport.shared.dto;

import com.smartairport.shared.domain.RideStatus;
import com.smartairport.shared.domain.ServiceType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Data Transfer Object for ride responses.
 * PII-safe: Never exposes the driver's real phone number.
 */
public record RideResponseDTO(
        UUID id,
        String riderName,
        double pickupLatitude,
        double pickupLongitude,
        double dropoffLatitude,
        double dropoffLongitude,
        int passengers,
        int luggageTcu,
        ServiceType serviceType,
        RideStatus status,
        UUID vehicleId,
        String driverProxyId,       // PII masked — never the real phone
        BigDecimal fareAmount,
        BigDecimal surgeMultiplier,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt
) {
}
