package com.smartairport.realtime;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * Realtime Service — WebSocket Push Layer.
 * <p>
 * Provides real-time driver tracking over WebSockets (endpoint: /v1/ws/rides/{id}).
 * Uses Redis Pub/Sub to receive driver location updates and push GeoJSON payloads
 * to connected clients. Includes Outbox pattern for offline message buffering.
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class RealtimeServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(RealtimeServiceApplication.class, args);
    }
}
