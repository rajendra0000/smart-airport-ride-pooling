package com.smartairport.geospatial.service;

import com.smartairport.geospatial.config.GeospatialConfig;
import com.smartairport.geospatial.model.DriverLocationUpdate;
import com.uber.h3core.H3Core;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

/**
 * Driver Location Ingestion Service — high-throughput processing pipeline.
 * <p>
 * On each driver ping:
 * <ol>
 *   <li>Update Redis GEO key ({@code driver:geo}) with lat/lon</li>
 *   <li>Publish location event to Kafka ({@code driver.location})</li>
 *   <li>Update H3 supply count ({@code h3:supply:{index}}) for surge pricing</li>
 * </ol>
 */
@Service
public class DriverLocationIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DriverLocationIngestionService.class);

    private final StringRedisTemplate redisTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final GeospatialConfig config;
    private final H3Core h3;

    public DriverLocationIngestionService(StringRedisTemplate redisTemplate,
                                           KafkaTemplate<String, Object> kafkaTemplate,
                                           GeospatialConfig config) {
        this.redisTemplate = redisTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.config = config;
        try {
            this.h3 = H3Core.newInstance();
        } catch (IOException e) {
            throw new RuntimeException("Failed to initialize H3Core", e);
        }
    }

    /**
     * Process an incoming driver location ping.
     */
    public void ingest(DriverLocationUpdate update) {
        String driverId = update.driverId().toString();

        // 1. Update Redis GEO — O(log(N)) GEOADD
        redisTemplate.opsForGeo().add(
                config.getRedisGeoKey(),
                new Point(update.longitude(), update.latitude()),
                driverId
        );

        // 2. Publish to Kafka for downstream consumers (realtime-service, analytics)
        Map<String, Object> event = Map.of(
                "driverId", driverId,
                "latitude", update.latitude(),
                "longitude", update.longitude(),
                "bearing", update.bearing(),
                "timestamp", update.timestamp().toString()
        );
        kafkaTemplate.send(config.getKafkaTopic(), driverId, event);

        // 3. Update H3 supply count for surge pricing
        long h3Index = h3.latLngToCell(update.latitude(), update.longitude(), config.getH3Resolution());
        String supplyKey = "h3:supply:" + h3Index;
        redisTemplate.opsForValue().set(supplyKey, "1", Duration.ofMinutes(2));
        // Note: in production, these would be atomic INCR/DECR per cell with TTL

        log.debug("📍 Ingested location for driver {} → [{}, {}] bearing={}°",
                driverId, update.latitude(), update.longitude(), update.bearing());
    }
}
