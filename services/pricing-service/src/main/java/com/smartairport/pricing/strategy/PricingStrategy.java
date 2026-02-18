package com.smartairport.pricing.strategy;

import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;

/**
 * Strategy Pattern interface for fare calculation.
 * <p>
 * Implementations:
 * <ul>
 *   <li>{@link StandardStrategy} — base fare only, no surge</li>
 *   <li>{@link SurgeStrategy} — applies H3-based surge multiplier</li>
 *   <li>{@link AirportPoolStrategy} — surge + 0.75x pool discount</li>
 * </ul>
 */
public interface PricingStrategy {

    /**
     * Calculates the fare for the given request.
     *
     * @param request         Pricing request with trip details
     * @param config          Pricing configuration
     * @param surgeMultiplier Current surge multiplier for the pickup H3 cell
     * @return Full fare breakdown
     */
    PricingResponse calculateFare(PricingRequest request, PricingConfig config, double surgeMultiplier);
}
