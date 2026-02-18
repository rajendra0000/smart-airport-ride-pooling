package com.smartairport.pricing.strategy;

import com.smartairport.pricing.config.PricingConfig;
import com.smartairport.pricing.model.PricingRequest;
import com.smartairport.pricing.model.PricingResponse;
import com.smartairport.shared.domain.ServiceType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for all pricing strategies.
 */
class PricingStrategyTest {

    private PricingConfig config;

    @BeforeEach
    void setUp() {
        config = new PricingConfig();
        config.setBaseFare(5.00);
        config.setPerKmRate(2.50);
        config.setPerMinuteRate(0.35);

        PricingConfig.Luggage luggage = new PricingConfig.Luggage();
        luggage.setSecondBagFee(2.00);
        luggage.setAdditionalBagFee(5.00);
        config.setLuggage(luggage);

        PricingConfig.Surge surge = new PricingConfig.Surge();
        surge.setCap(3.0);
        surge.setDemandThreshold(1.5);
        config.setSurge(surge);

        PricingConfig.Pool pool = new PricingConfig.Pool();
        pool.setDiscountMultiplier(0.75);
        config.setPool(pool);
    }

    // ─── Standard Strategy ───────────────────────────────────

    @Nested
    @DisplayName("StandardStrategy")
    class StandardTests {

        private final StandardStrategy strategy = new StandardStrategy();

        @Test
        @DisplayName("Standard fare: 10km, 15min, 0 bags → $5 + $25 + $5.25 = $35.25")
        void standardFare_noBags() {
            PricingRequest request = new PricingRequest(10, 15, 0, ServiceType.STANDARD, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 1.0);

            assertFare("5.00", response.baseFare());
            assertFare("25.00", response.distanceFare());
            assertFare("5.25", response.timeFare());
            assertFare("0", response.luggageFee());
            assertFare("1.00", response.surgeMultiplier());
            assertFare("1.00", response.poolDiscount());
            assertFare("35.25", response.totalFare());
        }

        @Test
        @DisplayName("Standard fare: 5km, 10min, 3 bags → $5 + $12.50 + $3.50 + $7 = $28.00")
        void standardFare_withLuggage() {
            PricingRequest request = new PricingRequest(5, 10, 3, ServiceType.STANDARD, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 1.0);

            assertFare("7.00", response.luggageFee());
            assertFare("28.00", response.totalFare());
        }
    }

    // ─── Surge Strategy ──────────────────────────────────────

    @Nested
    @DisplayName("SurgeStrategy")
    class SurgeTests {

        private final SurgeStrategy strategy = new SurgeStrategy();

        @Test
        @DisplayName("Surge 2.0x: 10km, 15min, 0 bags → ($35.25 × 2.0) = $70.50")
        void surgeFare_2x() {
            PricingRequest request = new PricingRequest(10, 15, 0, ServiceType.STANDARD, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 2.0);

            assertFare("2.00", response.surgeMultiplier());
            assertFare("70.50", response.totalFare());
        }

        @Test
        @DisplayName("Surge capped at 3.0x: input 5.0 → applied as 3.0")
        void surgeCapped() {
            PricingRequest request = new PricingRequest(10, 15, 0, ServiceType.STANDARD, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 5.0);

            assertFare("3.00", response.surgeMultiplier());
            // ($5 + $25 + $5.25) × 3.0 = $105.75
            assertFare("105.75", response.totalFare());
        }

        @Test
        @DisplayName("Surge does NOT multiply luggage fee")
        void surgeDoesNotApplyToLuggage() {
            PricingRequest request = new PricingRequest(10, 15, 3, ServiceType.STANDARD, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 2.0);

            // Luggage fee: $7.00 (not multiplied)
            assertFare("7.00", response.luggageFee());
            // Fare: $35.25 × 2.0 + $7.00 = $77.50
            assertFare("77.50", response.totalFare());
        }
    }

    // ─── Airport Pool Strategy ───────────────────────────────

    @Nested
    @DisplayName("AirportPoolStrategy")
    class AirportPoolTests {

        private final AirportPoolStrategy strategy = new AirportPoolStrategy();

        @Test
        @DisplayName("Pool: surge 1.5x, 10km, 15min, 3 bags → fare×1.5×0.75 + $7")
        void poolWithSurge() {
            PricingRequest request = new PricingRequest(10, 15, 3, ServiceType.POOL, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 1.5);

            assertFare("1.50", response.surgeMultiplier());
            assertFare("0.75", response.poolDiscount());
            assertFare("7.00", response.luggageFee());
            // SubTotal = $35.25, surged = $35.25 × 1.50 = $52.88, pooled = $52.88 × 0.75 = $39.66
            // Total = $39.66 + $7.00 = $46.66
            assertFare("46.66", response.totalFare());
        }

        @Test
        @DisplayName("Pool with no surge: 5km, 10min, 0 bags → $21 × 0.75 = $15.75")
        void poolNoSurge() {
            PricingRequest request = new PricingRequest(5, 10, 0, ServiceType.POOL, 0L);
            PricingResponse response = strategy.calculateFare(request, config, 1.0);

            assertFare("0.75", response.poolDiscount());
            // SubTotal = $5 + $12.50 + $3.50 = $21.00 × 1.0 × 0.75 = $15.75
            assertFare("15.75", response.totalFare());
        }
    }

    // ─── Utility ─────────────────────────────────────────────

    /**
     * Value-equal BigDecimal comparator (ignores scale differences).
     * BigDecimal.equals is scale-sensitive: 5.0 ≠ 5.00.
     */
    private static void assertFare(String expected, BigDecimal actual) {
        BigDecimal exp = new BigDecimal(expected);
        assertTrue(exp.compareTo(actual) == 0,
                "Expected " + expected + " but was " + actual);
    }
}
