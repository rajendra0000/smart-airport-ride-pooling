package com.smartairport.realtime.handler;

import com.smartairport.realtime.service.OutboxService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.ReactiveSubscription;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketHandler;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.WebSocketSession;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * WebSocket handler for real-time ride tracking.
 * <p>
 * Endpoint: {@code /v1/ws/rides/{id}}
 * <p>
 * Lifecycle:
 * <ol>
 *   <li>On Connect: Extract rideId from URI, flush pending messages (outbox)</li>
 *   <li>Subscribe to Redis Pub/Sub channel {@code user:updates:{rideId}}</li>
 *   <li>Push GeoJSON payloads to the client as they arrive</li>
 *   <li>On disconnect/error: Unsubscribe from Redis</li>
 * </ol>
 */
@Component
public class RideTrackingHandler implements WebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(RideTrackingHandler.class);

    private final ReactiveStringRedisTemplate redisTemplate;
    private final OutboxService outboxService;

    public RideTrackingHandler(ReactiveStringRedisTemplate redisTemplate,
                                OutboxService outboxService) {
        this.redisTemplate = redisTemplate;
        this.outboxService = outboxService;
    }

    @Override
    public Mono<Void> handle(WebSocketSession session) {
        String rideId = extractRideId(session);
        log.info("🔌 WebSocket connected: rideId={}, sessionId={}", rideId, session.getId());

        // 1. Flush any pending messages from when client was offline
        Flux<String> pendingMessages = outboxService.flushPendingMessages(rideId);

        // 2. Subscribe to Redis Pub/Sub for live updates
        ChannelTopic topic = new ChannelTopic("user:updates:" + rideId);
        Flux<String> liveUpdates = redisTemplate.listenTo(topic)
                .map(ReactiveSubscription.Message::getMessage)
                .doOnSubscribe(s -> log.info("📡 Subscribed to Redis channel: {}", topic.getTopic()))
                .doOnCancel(() -> log.info("📡 Unsubscribed from Redis channel: {}", topic.getTopic()));

        // 3. Merge pending + live messages and send to WebSocket
        Flux<WebSocketMessage> outbound = Flux.concat(pendingMessages, liveUpdates)
                .map(payload -> session.textMessage(payload))
                .doOnError(e -> log.warn("⚠️ WebSocket send error for ride {}: {}", rideId, e.getMessage()));

        // 4. Receive (consume) incoming messages (keep-alive pings from client)
        Mono<Void> inbound = session.receive()
                .doOnNext(msg -> log.trace("↩️ Received from client (ride {}): {}", rideId, msg.getPayloadAsText()))
                .then();

        // Run both inbound and outbound concurrently
        return Mono.zip(session.send(outbound), inbound).then();
    }

    /**
     * Extract ride ID from the WebSocket URI path: /v1/ws/rides/{id}
     */
    private String extractRideId(WebSocketSession session) {
        String path = session.getHandshakeInfo().getUri().getPath();
        // Path format: /v1/ws/rides/{rideId}
        String[] segments = path.split("/");
        if (segments.length > 0) {
            return segments[segments.length - 1];
        }
        return "unknown";
    }
}
