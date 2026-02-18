package com.smartairport.geospatial.service;

import com.smartairport.geospatial.config.GeospatialConfig;
import com.smartairport.geospatial.model.DriverLocationUpdate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.core.GeoOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DriverLocationIngestionService}.
 */
@ExtendWith(MockitoExtension.class)
class DriverLocationIngestionServiceTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private GeoOperations<String, String> geoOps;
    @Mock private ValueOperations<String, String> valueOps;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    private GeospatialConfig config;
    private DriverLocationIngestionService service;

    @BeforeEach
    void setUp() {
        config = new GeospatialConfig();
        config.setRedisGeoKey("driver:geo");
        config.setKafkaTopic("driver.location");
        config.setH3Resolution(9);

        when(redisTemplate.opsForGeo()).thenReturn(geoOps);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        service = new DriverLocationIngestionService(redisTemplate, kafkaTemplate, config);
    }

    @Test
    @DisplayName("Ingest updates Redis GEO with driver location")
    void ingest_updatesRedisGeo() {
        UUID driverId = UUID.randomUUID();
        DriverLocationUpdate update = new DriverLocationUpdate(
                driverId, 37.6213, -122.3790, 45.0, Instant.now()
        );

        service.ingest(update);

        verify(geoOps).add(
                eq("driver:geo"),
                any(Point.class),
                eq(driverId.toString())
        );
    }

    @Test
    @DisplayName("Ingest publishes Kafka event with correct topic and key")
    @SuppressWarnings("unchecked")
    void ingest_publishesKafkaEvent() {
        UUID driverId = UUID.randomUUID();
        DriverLocationUpdate update = new DriverLocationUpdate(
                driverId, 37.6213, -122.3790, 120.0, Instant.now()
        );

        service.ingest(update);

        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(kafkaTemplate).send(
                eq("driver.location"),
                eq(driverId.toString()),
                captor.capture()
        );

        Map<String, Object> event = captor.getValue();
        assertEquals(driverId.toString(), event.get("driverId"));
        assertEquals(37.6213, event.get("latitude"));
        assertEquals(-122.3790, event.get("longitude"));
        assertEquals(120.0, event.get("bearing"));
    }

    @Test
    @DisplayName("Ingest updates H3 supply count in Redis")
    void ingest_updatesH3Supply() {
        UUID driverId = UUID.randomUUID();
        DriverLocationUpdate update = new DriverLocationUpdate(
                driverId, 37.6213, -122.3790, 0.0, Instant.now()
        );

        service.ingest(update);

        // Verify H3 supply key was set (key format: h3:supply:{h3Index})
        verify(valueOps).set(
                argThat(key -> key.startsWith("h3:supply:")),
                eq("1"),
                eq(Duration.ofMinutes(2))
        );
    }

    @Test
    @DisplayName("GeoJSON coordinates use [longitude, latitude] ordering")
    void ingest_geoJsonOrdering() {
        UUID driverId = UUID.randomUUID();
        DriverLocationUpdate update = new DriverLocationUpdate(
                driverId, 37.6213, -122.3790, 90.0, Instant.now()
        );

        service.ingest(update);

        ArgumentCaptor<Point> pointCaptor = ArgumentCaptor.forClass(Point.class);
        verify(geoOps).add(eq("driver:geo"), pointCaptor.capture(), eq(driverId.toString()));

        // Redis GEO uses (longitude, latitude) = Point(x, y)
        Point point = pointCaptor.getValue();
        assertEquals(-122.3790, point.getX(), 0.0001);  // longitude
        assertEquals(37.6213, point.getY(), 0.0001);     // latitude
    }
}
