package com.smartairport.realtime.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartairport.realtime.model.GeoJsonPayload;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Location Broadcast Listener — bridges Kafka → Redis Pub/Sub.
 * <p>
 * Consumes driver location events from Kafka topic {@code driver.location},
 * converts them to GeoJSON format, and publishes to the Redis Pub/Sub channel
 * {@code user:updates:{rideId}} for WebSocket delivery.
 * <p>
 * Note: In a full system, the ride-to-driver mapping would be stored in Redis
 * after matching. Here we publish on the driver's assigned ride channel.
 */
@Service
public class LocationBroadcastListener {

    private static final Logger log = LoggerFactory.getLogger(LocationBroadcastListener.class);
    private static final String CHANNEL_PREFIX = "user:updates:";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public LocationBroadcastListener(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * Kafka consumer — receives driver.location events and republishes as GeoJSON
     * on Redis Pub/Sub for WebSocket clients.
     */
    @KafkaListener(topics = "driver.location", groupId = "realtime-service")
    public void onDriverLocation(Map<String, Object> event) {
        try {
            String driverId = (String) event.get("driverId");
            double lat = ((Number) event.get("latitude")).doubleValue();
            double lon = ((Number) event.get("longitude")).doubleValue();
            double bearing = ((Number) event.get("bearing")).doubleValue();
            String timestamp = (String) event.get("timestamp");

            // Look up which ride this driver is assigned to
            String rideId = lookupRideForDriver(driverId);
            if (rideId == null) {
                return;  // driver not on an active ride
            }

            // Build GeoJSON payload
            GeoJsonPayload payload = GeoJsonPayload.of(driverId, lat, lon, bearing, timestamp);
            String json = objectMapper.writeValueAsString(payload);

            // Publish to Redis Pub/Sub channel for this ride
            String channel = CHANNEL_PREFIX + rideId;
            redisTemplate.convertAndSend(channel, json).subscribe();

            log.debug("📡 Published GeoJSON to {} for driver {}", channel, driverId);
        } catch (Exception e) {
            log.error("❌ Failed to process driver location event: {}", e.getMessage(), e);
        }
    }

    /**
     * Lookup the active ride for a driver.
     * In production, this would query Redis (e.g., driver:ride:{driverId}).
     * Here we use a simple Redis GET.
     */
    private String lookupRideForDriver(String driverId) {
        return redisTemplate.opsForValue()
                .get("driver:ride:" + driverId)
                .block();
    }
}
