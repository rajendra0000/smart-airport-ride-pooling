package com.smartairport.pricing.strategy;

import com.smartairport.pricing.calculator.LuggageFeeCalculator;
import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Standard pricing strategy — no surge, no pool discount.
 * <p>
 * Formula: {@code Total = baseFare + (km × perKmRate) + (min × perMinuteRate) + luggageFee}
 */
@Component("standardStrategy")
public class StandardStrategy implements PricingStrategy {

    @Override
    public PricingResponse calculateFare(PricingRequest request, PricingConfig config,
                                          double surgeMultiplier) {
        BigDecimal baseFare = BigDecimal.valueOf(config.getBaseFare())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal distanceFare = BigDecimal.valueOf(request.distanceKm())
                .multiply(BigDecimal.valueOf(config.getPerKmRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal timeFare = BigDecimal.valueOf(request.durationMinutes())
                .multiply(BigDecimal.valueOf(config.getPerMinuteRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal luggageFee = LuggageFeeCalculator.calculate(request.bags(), config);

        // Standard: no surge, no pool discount
        BigDecimal subTotal = baseFare.add(distanceFare).add(timeFare);
        BigDecimal totalFare = subTotal.add(luggageFee).setScale(2, RoundingMode.HALF_UP);

        return new PricingResponse(
                baseFare, distanceFare, timeFare, luggageFee,
                BigDecimal.ONE,  // no surge
                BigDecimal.ONE,  // no pool discount
                totalFare
        );
    }
}
