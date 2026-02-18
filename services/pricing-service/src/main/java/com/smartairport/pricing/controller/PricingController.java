package com.smartairport.pricing.controller;

import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import com.smartairport.pricing.service.PricingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Pricing REST Controller — exposes fare calculation endpoint.
 * <p>
 * Endpoint: {@code POST /v1/pricing/calculate}
 * <p>
 * Returns a full fare breakdown including base, distance, time, luggage,
 * surge multiplier, pool discount, and total fare.
 */
@RestController
@RequestMapping("/v1/pricing")
public class PricingController {

    private static final Logger log = LoggerFactory.getLogger(PricingController.class);

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    /**
     * POST /v1/pricing/calculate — Calculate fare for a ride.
     */
    @PostMapping("/calculate")
    public ResponseEntity<PricingResponse> calculateFare(@RequestBody PricingRequest request) {
        log.info("POST /v1/pricing/calculate — {} km, {} min, {} bags, type: {}",
                request.distanceKm(), request.durationMinutes(),
                request.bags(), request.serviceType());

        PricingResponse response = pricingService.calculateFare(request);
        return ResponseEntity.ok(response);
    }
}
