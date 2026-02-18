package com.smartairport.pricing.strategy;

import com.smartairport.pricing.calculator.LuggageFeeCalculator;
import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Surge pricing strategy — applies H3-based surge multiplier to the base fare.
 * <p>
 * Formula: {@code Total = (baseFare + km×rate + min×rate) × surgeMultiplier + luggageFee}
 * <p>
 * <b>Surge cap:</b> Hard-capped at 3.0× to prevent extreme pricing.
 * Luggage fee is NOT multiplied by surge (it's a flat surcharge).
 */
@Component("surgeStrategy")
public class SurgeStrategy implements PricingStrategy {

    @Override
    public PricingResponse calculateFare(PricingRequest request, PricingConfig config,
                                          double surgeMultiplier) {
        // Enforce surge cap
        double cappedSurge = Math.min(surgeMultiplier, config.getSurge().getCap());

        BigDecimal baseFare = BigDecimal.valueOf(config.getBaseFare())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal distanceFare = BigDecimal.valueOf(request.distanceKm())
                .multiply(BigDecimal.valueOf(config.getPerKmRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal timeFare = BigDecimal.valueOf(request.durationMinutes())
                .multiply(BigDecimal.valueOf(config.getPerMinuteRate()))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal luggageFee = LuggageFeeCalculator.calculate(request.bags(), config);

        BigDecimal surgeBD = BigDecimal.valueOf(cappedSurge).setScale(2, RoundingMode.HALF_UP);

        // Surge applies to ride fare, NOT luggage fee
        BigDecimal subTotal = baseFare.add(distanceFare).add(timeFare);
        BigDecimal surgedFare = subTotal.multiply(surgeBD).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalFare = surgedFare.add(luggageFee);

        return new PricingResponse(
                baseFare, distanceFare, timeFare, luggageFee,
                surgeBD,
                BigDecimal.ONE,  // no pool discount
                totalFare
        );
    }
}
