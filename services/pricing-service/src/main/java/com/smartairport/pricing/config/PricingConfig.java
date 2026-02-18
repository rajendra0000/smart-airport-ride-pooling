package com.smartairport.pricing.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Pricing configuration — binds all YAML pricing parameters.
 * <p>
 * Example YAML:
 * <pre>
 * pricing:
 *   base-fare: 5.00
 *   per-km-rate: 2.50
 *   per-minute-rate: 0.35
 *   luggage:
 *     second-bag-fee: 2.00
 *     additional-bag-fee: 5.00
 *   surge:
 *     cap: 3.0
 *     calculation-interval-ms: 30000
 *     demand-threshold: 1.5
 *   pool:
 *     discount-multiplier: 0.75
 * </pre>
 */
@Configuration
@ConfigurationProperties(prefix = "pricing")
public class PricingConfig {

    private double baseFare = 5.00;
    private double perKmRate = 2.50;
    private double perMinuteRate = 0.35;
    private Luggage luggage = new Luggage();
    private Surge surge = new Surge();
    private Pool pool = new Pool();

    // ─── Getters & Setters ───────────────────────────────────

    public double getBaseFare() { return baseFare; }
    public void setBaseFare(double baseFare) { this.baseFare = baseFare; }

    public double getPerKmRate() { return perKmRate; }
    public void setPerKmRate(double perKmRate) { this.perKmRate = perKmRate; }

    public double getPerMinuteRate() { return perMinuteRate; }
    public void setPerMinuteRate(double perMinuteRate) { this.perMinuteRate = perMinuteRate; }

    public Luggage getLuggage() { return luggage; }
    public void setLuggage(Luggage luggage) { this.luggage = luggage; }

    public Surge getSurge() { return surge; }
    public void setSurge(Surge surge) { this.surge = surge; }

    public Pool getPool() { return pool; }
    public void setPool(Pool pool) { this.pool = pool; }

    // ─── Nested config classes ───────────────────────────────

    public static class Luggage {
        private double secondBagFee = 2.00;
        private double additionalBagFee = 5.00;

        public double getSecondBagFee() { return secondBagFee; }
        public void setSecondBagFee(double secondBagFee) { this.secondBagFee = secondBagFee; }

        public double getAdditionalBagFee() { return additionalBagFee; }
        public void setAdditionalBagFee(double additionalBagFee) { this.additionalBagFee = additionalBagFee; }
    }

    public static class Surge {
        private double cap = 3.0;
        private long calculationIntervalMs = 30000;
        private double demandThreshold = 1.5;

        public double getCap() { return cap; }
        public void setCap(double cap) { this.cap = cap; }

        public long getCalculationIntervalMs() { return calculationIntervalMs; }
        public void setCalculationIntervalMs(long calculationIntervalMs) {
            this.calculationIntervalMs = calculationIntervalMs;
        }

        public double getDemandThreshold() { return demandThreshold; }
        public void setDemandThreshold(double demandThreshold) {
            this.demandThreshold = demandThreshold;
        }
    }

    public static class Pool {
        private double discountMultiplier = 0.75;

        public double getDiscountMultiplier() { return discountMultiplier; }
        public void setDiscountMultiplier(double discountMultiplier) {
            this.discountMultiplier = discountMultiplier;
        }
    }
}
