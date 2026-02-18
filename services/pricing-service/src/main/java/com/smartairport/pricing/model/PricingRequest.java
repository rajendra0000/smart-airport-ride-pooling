package com.smartairport.pricing.model;

import com.smartairport.shared.domain.ServiceType;

/**
 * Pricing request DTO — input to the pricing engine.
 *
 * @param distanceKm      Estimated trip distance in kilometers
 * @param durationMinutes Estimated trip duration in minutes
 * @param bags            Number of luggage bags (for surcharge calculation)
 * @param serviceType     STANDARD or POOL
 * @param pickupH3Index   H3 index (Resolution 9) of the pickup location for surge lookup
 */
public record PricingRequest(
        double distanceKm,
        double durationMinutes,
        int bags,
        ServiceType serviceType,
        long pickupH3Index
) {}
