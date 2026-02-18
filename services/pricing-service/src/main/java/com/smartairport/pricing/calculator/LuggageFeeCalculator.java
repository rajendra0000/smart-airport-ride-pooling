package com.smartairport.pricing.calculator;

import com.smartairport.pricing.config.PricingConfig;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Luggage fee calculator — implements the airport surcharge logic.
 * <p>
 * Fee schedule:
 * <ul>
 *   <li>0–1 bags: FREE</li>
 *   <li>2nd bag: +$2.00 (configurable via {@code pricing.luggage.second-bag-fee})</li>
 *   <li>3rd bag and beyond: +$5.00/each (via {@code pricing.luggage.additional-bag-fee})</li>
 * </ul>
 *
 * Example: 5 bags → $0 + $2.00 + $5.00 + $5.00 + $5.00 = $17.00
 */
public final class LuggageFeeCalculator {

    private LuggageFeeCalculator() {}

    /**
     * Calculates the luggage surcharge based on bag count.
     *
     * @param bags   Number of luggage bags
     * @param config Pricing configuration with fee amounts
     * @return Total luggage surcharge amount
     */
    public static BigDecimal calculate(int bags, PricingConfig config) {
        if (bags <= 1) {
            return BigDecimal.ZERO;
        }

        BigDecimal fee = BigDecimal.ZERO;

        // 2nd bag fee
        fee = fee.add(BigDecimal.valueOf(config.getLuggage().getSecondBagFee()));

        // 3rd+ bags: additional fee per bag
        if (bags > 2) {
            int additionalBags = bags - 2;
            fee = fee.add(BigDecimal.valueOf(config.getLuggage().getAdditionalBagFee())
                    .multiply(BigDecimal.valueOf(additionalBags)));
        }

        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}
