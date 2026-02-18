package com.smartairport.trip.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Publishes trip lifecycle events to Kafka topics.
 * SERIALIZATION FIX: Manually converts Maps to JSON Strings to match StringSerializer config.
 */
@Component
public class TripEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TripEventPublisher.class);

    private static final String TOPIC_RIDE_REQUESTED = "ride.requested";
    private static final String TOPIC_TRIP_COMPLETED = "trip.completed";
    private static final String TOPIC_TRIP_CANCELLED = "trip.cancelled";

    // Change <String, Object> to <String, String> to match your StringSerializer configuration
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public TripEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Publishes a ride.requested event after a new ride is saved.
     */
    public void publishRideRequested(UUID rideId, double pickupLat, double pickupLon,
                                     int passengers, int luggageTcu, String serviceType) {
        try {
            Map<String, Object> event = Map.of(
                    "eventType", "RIDE_REQUESTED",
                    "rideId", rideId.toString(),
                    "pickupLatitude", pickupLat,
                    "pickupLongitude", pickupLon,
                    "passengers", passengers,
                    "luggageTcu", luggageTcu,
                    "serviceType", serviceType,
                    "timestamp", OffsetDateTime.now().toString()
            );

            // FIX: Convert Map to JSON String
            String jsonPayload = objectMapper.writeValueAsString(event);

            kafkaTemplate.send(TOPIC_RIDE_REQUESTED, rideId.toString(), jsonPayload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("❌ Failed to publish ride.requested: {}", ex.getMessage());
                        } else {
                            log.info("📤 Published ride.requested for ride {}", rideId);
                        }
                    });
        } catch (JsonProcessingException e) {
            log.error("❌ Serialization Error for ride.requested: {}", e.getMessage());
        }
    }

    /**
     * Publishes a trip.completed event.
     */
    public void publishTripCompleted(UUID rideId, UUID vehicleId, String fareAmount) {
        try {
            Map<String, Object> event = Map.of(
                    "eventType", "TRIP_COMPLETED",
                    "rideId", rideId.toString(),
                    "vehicleId", vehicleId != null ? vehicleId.toString() : "",
                    "fareAmount", fareAmount,
                    "timestamp", OffsetDateTime.now().toString()
            );

            String jsonPayload = objectMapper.writeValueAsString(event);

            kafkaTemplate.send(TOPIC_TRIP_COMPLETED, rideId.toString(), jsonPayload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("❌ Failed to publish trip.completed: {}", ex.getMessage());
                        } else {
                            log.info("📤 Published trip.completed for ride {}", rideId);
                        }
                    });
        } catch (JsonProcessingException e) {
            log.error("❌ Serialization Error for trip.completed: {}", e.getMessage());
        }
    }

    /**
     * Publishes a trip.cancelled event.
     */
    public void publishTripCancelled(UUID rideId, boolean cancellationFee) {
        try {
            Map<String, Object> event = Map.of(
                    "eventType", "TRIP_CANCELLED",
                    "rideId", rideId.toString(),
                    "cancellationFeeApplied", cancellationFee,
                    "timestamp", OffsetDateTime.now().toString()
            );

            String jsonPayload = objectMapper.writeValueAsString(event);

            kafkaTemplate.send(TOPIC_TRIP_CANCELLED, rideId.toString(), jsonPayload)
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.error("❌ Failed to publish trip.cancelled: {}", ex.getMessage());
                        } else {
                            log.info("📤 Published trip.cancelled for ride {}", rideId);
                        }
                    });
        } catch (JsonProcessingException e) {
            log.error("❌ Serialization Error for trip.cancelled: {}", e.getMessage());
        }
    }
}