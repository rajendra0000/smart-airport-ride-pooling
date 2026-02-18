package com.smartairport.pricing.calculator;

import com.smartairport.pricing.config.PricingConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link LuggageFeeCalculator}.
 * Verifies the airport surcharge schedule:
 * 0-1 bags = $0, 2nd bag = +$2, 3+ bags = +$5/each.
 */
class LuggageFeeCalculatorTest {

    private PricingConfig config;

    @BeforeEach
    void setUp() {
        config = new PricingConfig();
        PricingConfig.Luggage luggage = new PricingConfig.Luggage();
        luggage.setSecondBagFee(2.00);
        luggage.setAdditionalBagFee(5.00);
        config.setLuggage(luggage);
    }

    @Test
    @DisplayName("0 bags → $0.00")
    void zeroBags() {
        assertEquals(BigDecimal.ZERO,
                LuggageFeeCalculator.calculate(0, config));
    }

    @Test
    @DisplayName("1 bag → $0.00 (first bag free)")
    void oneBag() {
        assertEquals(BigDecimal.ZERO,
                LuggageFeeCalculator.calculate(1, config));
    }

    @Test
    @DisplayName("2 bags → $2.00 (second bag surcharge)")
    void twoBags() {
        assertEquals(new BigDecimal("2.00"),
                LuggageFeeCalculator.calculate(2, config));
    }

    @Test
    @DisplayName("3 bags → $7.00 ($2 + $5)")
    void threeBags() {
        assertEquals(new BigDecimal("7.00"),
                LuggageFeeCalculator.calculate(3, config));
    }

    @Test
    @DisplayName("5 bags → $17.00 ($2 + $5×3)")
    void fiveBags() {
        assertEquals(new BigDecimal("17.00"),
                LuggageFeeCalculator.calculate(5, config));
    }

    @Test
    @DisplayName("10 bags → $42.00 ($2 + $5×8)")
    void tenBags() {
        assertEquals(new BigDecimal("42.00"),
                LuggageFeeCalculator.calculate(10, config));
    }
}
