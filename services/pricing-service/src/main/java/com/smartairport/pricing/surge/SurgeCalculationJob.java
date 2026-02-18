package com.smartairport.pricing.surge;

import com.smartairport.pricing.config.PricingConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Surge Calculation Job — runs every 30 seconds.
 * <p>
 * Aggregates requests_count vs drivers_count per H3 cell from Redis
 * and computes the surge multiplier based on demand/supply ratio.
 * <p>
 * Formula: {@code surge = min(demand / supply, SURGE_CAP)}
 * <p>
 * H3 cell request counts are maintained by the matching engine.
 * Driver counts come from the realtime-service location updates.
 */
@Component
public class SurgeCalculationJob {

    private static final Logger log = LoggerFactory.getLogger(SurgeCalculationJob.class);
    private static final String DEMAND_KEY_PREFIX = "h3:demand:";
    private static final String SUPPLY_KEY_PREFIX = "h3:supply:";

    private final StringRedisTemplate redisTemplate;
    private final SurgeDataService surgeDataService;
    private final PricingConfig pricingConfig;

    public SurgeCalculationJob(StringRedisTemplate redisTemplate,
                                SurgeDataService surgeDataService,
                                PricingConfig pricingConfig) {
        this.redisTemplate = redisTemplate;
        this.surgeDataService = surgeDataService;
        this.pricingConfig = pricingConfig;
    }

    /**
     * Scheduled every 30 seconds — recalculates surge multipliers per H3 cell.
     */
    @Scheduled(fixedRateString = "${pricing.surge.calculation-interval-ms:30000}")
    public void calculateSurge() {
        log.info("⚡ Surge calculation started");

        // Discover all H3 cells with demand data
        Set<String> demandKeys = redisTemplate.keys(DEMAND_KEY_PREFIX + "*");
        if (demandKeys == null || demandKeys.isEmpty()) {
            log.info("   No demand data — skipping surge calculation");
            return;
        }

        double surgeCap = pricingConfig.getSurge().getCap();
        double threshold = pricingConfig.getSurge().getDemandThreshold();
        Map<String, Double> surgeMap = new HashMap<>();

        for (String demandKey : demandKeys) {
            String h3Str = demandKey.replace(DEMAND_KEY_PREFIX, "");
            long h3Index;
            try {
                h3Index = Long.parseLong(h3Str);
            } catch (NumberFormatException e) {
                continue;
            }

            double demand = getCountFromRedis(demandKey);
            double supply = getCountFromRedis(SUPPLY_KEY_PREFIX + h3Str);

            double multiplier = 1.0;
            if (supply > 0) {
                double ratio = demand / supply;
                if (ratio > threshold) {
                    // Linear surge: ratio above threshold scales the multiplier
                    multiplier = Math.min(ratio, surgeCap);
                }
            } else if (demand > 0) {
                // No drivers in the cell — max surge
                multiplier = surgeCap;
            }

            surgeDataService.updateSurgeMultiplier(h3Index, multiplier);
            surgeMap.put(h3Str, multiplier);
        }

        log.info("⚡ Surge calculation complete: {} cells updated (cap: {}x)",
                surgeMap.size(), surgeCap);
    }

    private double getCountFromRedis(String key) {
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) return 0;
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
