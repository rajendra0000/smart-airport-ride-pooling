package com.smartairport.matching.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Publishes matching events to Kafka topics.
 * <p>
 * When a ride is successfully matched to a driver, a {@code ride.matched} event
 * is published for downstream consumers (Trip Service, Notification Service, etc.).
 */
@Component
public class MatchingEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(MatchingEventPublisher.class);
    private static final String TOPIC_RIDE_MATCHED = "ride.matched";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public MatchingEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Publishes a ride.matched event after successful driver assignment.
     *
     * @param rideId    The ride UUID
     * @param vehicleId The assigned vehicle UUID
     * @param driverName The driver's name
     */
    public void publishRideMatched(UUID rideId, UUID vehicleId, String driverName) {
        Map<String, Object> event = Map.of(
                "eventType", "RIDE_MATCHED",
                "rideId", rideId.toString(),
                "vehicleId", vehicleId.toString(),
                "driverName", driverName,
                "timestamp", OffsetDateTime.now().toString()
        );

        kafkaTemplate.send(TOPIC_RIDE_MATCHED, rideId.toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.error("❌ Failed to publish ride.matched event for ride {}: {}",
                                rideId, ex.getMessage());
                    } else {
                        log.info("📤 Published ride.matched event: ride={}, vehicle={}",
                                rideId, vehicleId);
                    }
                });
    }
}
