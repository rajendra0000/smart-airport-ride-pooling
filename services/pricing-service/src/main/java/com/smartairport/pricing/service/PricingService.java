package com.smartairport.pricing.service;

import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import com.smartairport.pricing.strategy.AirportPoolStrategy;
import com.smartairport.pricing.strategy.PricingStrategy;
import com.smartairport.pricing.strategy.StandardStrategy;
import com.smartairport.pricing.strategy.SurgeStrategy;
import com.smartairport.pricing.surge.SurgeDataService;
import com.smartairport.shared.domain.ServiceType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Pricing Service facade — resolves the appropriate strategy based on
 * service type and current surge data, then delegates fare calculation.
 * <p>
 * Strategy resolution:
 * <ul>
 *   <li>{@code POOL} → {@link AirportPoolStrategy} (always includes surge + pool discount)</li>
 *   <li>{@code STANDARD} with surge > 1.0 → {@link SurgeStrategy}</li>
 *   <li>{@code STANDARD} without surge → {@link StandardStrategy}</li>
 * </ul>
 */
@Service
public class PricingService {

    private static final Logger log = LoggerFactory.getLogger(PricingService.class);

    private final StandardStrategy standardStrategy;
    private final SurgeStrategy surgeStrategy;
    private final AirportPoolStrategy airportPoolStrategy;
    private final SurgeDataService surgeDataService;
    private final PricingConfig pricingConfig;

    public PricingService(StandardStrategy standardStrategy,
                           SurgeStrategy surgeStrategy,
                           AirportPoolStrategy airportPoolStrategy,
                           SurgeDataService surgeDataService,
                           PricingConfig pricingConfig) {
        this.standardStrategy = standardStrategy;
        this.surgeStrategy = surgeStrategy;
        this.airportPoolStrategy = airportPoolStrategy;
        this.surgeDataService = surgeDataService;
        this.pricingConfig = pricingConfig;
    }

    /**
     * Calculates the fare for a ride request.
     * Automatically selects the appropriate pricing strategy.
     */
    public PricingResponse calculateFare(PricingRequest request) {
        // Get current surge multiplier for the pickup H3 cell
        double surgeMultiplier = surgeDataService.getSurgeMultiplier(request.pickupH3Index());

        // Resolve strategy
        PricingStrategy strategy = resolveStrategy(request.serviceType(), surgeMultiplier);

        PricingResponse response = strategy.calculateFare(request, pricingConfig, surgeMultiplier);

        log.info("💰 Fare calculated: {} (strategy: {}, surge: {}x, bags: {})",
                response.totalFare(), strategy.getClass().getSimpleName(),
                surgeMultiplier, request.bags());

        return response;
    }

    /**
     * Resolves strategy based on service type and surge level.
     */
    private PricingStrategy resolveStrategy(ServiceType serviceType, double surgeMultiplier) {
        if (serviceType == ServiceType.POOL) {
            return airportPoolStrategy;
        }
        if (surgeMultiplier > 1.0) {
            return surgeStrategy;
        }
        return standardStrategy;
    }
}
