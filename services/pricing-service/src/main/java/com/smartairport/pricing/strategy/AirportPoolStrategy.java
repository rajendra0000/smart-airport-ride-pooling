package com.smartairport.pricing.strategy;

import com.smartairport.pricing.calculator.LuggageFeeCalculator;
import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Airport Pool pricing strategy — combines surge with a pool discount.
 * <p>
 * Formula: {@code Total = (baseFare + km×rate + min×rate) × surgeMultiplier × poolDiscount + luggageFee}
 * <p>
 * Pool discount is a static multiplier (default 0.75×) applied AFTER surge.
 * Luggage fee is NOT affected by surge or pool discount.
 */
@Component("airportPoolStrategy")
public class AirportPoolStrategy implements PricingStrategy {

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
        BigDecimal poolDiscount = BigDecimal.valueOf(config.getPool().getDiscountMultiplier())
                .setScale(2, RoundingMode.HALF_UP);

        // Surge × Pool discount on ride fare; luggage fee is flat
        BigDecimal subTotal = baseFare.add(distanceFare).add(timeFare);
        BigDecimal surgedFare = subTotal.multiply(surgeBD).setScale(2, RoundingMode.HALF_UP);
        BigDecimal pooledFare = surgedFare.multiply(poolDiscount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalFare = pooledFare.add(luggageFee);

        return new PricingResponse(
                baseFare, distanceFare, timeFare, luggageFee,
                surgeBD,
                poolDiscount,
                totalFare
        );
    }
}
