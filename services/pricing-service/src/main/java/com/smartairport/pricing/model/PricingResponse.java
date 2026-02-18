package com.smartairport.pricing.model;

import java.math.BigDecimal;

/**
 * Pricing response DTO — full fare breakdown returned to the caller.
 * <p>
 * <b>Formula:</b> {@code totalFare = (baseFare + distanceFare + timeFare) * surgeMultiplier * poolDiscount + luggageFee}
 *
 * @param baseFare        Fixed base fare component
 * @param distanceFare    Distance-based fare (km × rate)
 * @param timeFare        Time-based fare (min × rate)
 * @param luggageFee      Luggage surcharge (1st bag free, 2nd=$2, 3rd+=$5 each)
 * @param surgeMultiplier Applied surge multiplier (1.0 = no surge, max 3.0)
 * @param poolDiscount    Pool discount multiplier (0.75 for POOL, 1.0 for STANDARD)
 * @param totalFare       Final computed fare
 */
public record PricingResponse(
        BigDecimal baseFare,
        BigDecimal distanceFare,
        BigDecimal timeFare,
        BigDecimal luggageFee,
        BigDecimal surgeMultiplier,
        BigDecimal poolDiscount,
        BigDecimal totalFare
) {}
