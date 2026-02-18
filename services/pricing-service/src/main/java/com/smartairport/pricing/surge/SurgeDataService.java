package com.smartairport.pricing.surge;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Surge Data Service — reads and writes surge multipliers from Redis.
 * <p>
 * Key format: {@code pricing:surge:{h3_index}}
 * <p>
 * Default multiplier: 1.0 (no surge) when no data exists for a cell.
 */
@Service
public class SurgeDataService {

    private static final Logger log = LoggerFactory.getLogger(SurgeDataService.class);
    private static final String KEY_PREFIX = "pricing:surge:";
    private static final Duration TTL = Duration.ofMinutes(2); // expire stale data

    private final StringRedisTemplate redisTemplate;

    public SurgeDataService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Get current surge multiplier for an H3 cell.
     *
     * @param h3Index H3 cell index (Resolution 9)
     * @return Surge multiplier (1.0 = no surge)
     */
    public double getSurgeMultiplier(long h3Index) {
        String key = KEY_PREFIX + h3Index;
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            return 1.0;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            log.warn("Invalid surge value for H3 {}: {}", h3Index, value);
            return 1.0;
        }
    }

    /**
     * Update surge multiplier for an H3 cell.
     *
     * @param h3Index    H3 cell index
     * @param multiplier Surge multiplier to store
     */
    public void updateSurgeMultiplier(long h3Index, double multiplier) {
        String key = KEY_PREFIX + h3Index;
        redisTemplate.opsForValue().set(key, String.valueOf(multiplier), TTL);
        log.debug("Updated surge for H3 {}: {}x", h3Index, multiplier);
    }
}
