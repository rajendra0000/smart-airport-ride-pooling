package com.smartairport.realtime.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * Outbox Service — buffers messages for offline WebSocket clients.
 * <p>
 * When a WS push fails (client disconnected), messages are stored in a Redis List:
 * {@code pending:msgs:{rideId}}
 * <p>
 * On reconnect, all pending messages are flushed to the client.
 * Messages expire after 30 minutes to prevent unbounded growth.
 */
@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);
    private static final String KEY_PREFIX = "pending:msgs:";
    private static final Duration MESSAGE_TTL = Duration.ofMinutes(30);

    private final ReactiveStringRedisTemplate redisTemplate;

    public OutboxService(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Buffer a message for an offline client.
     *
     * @param rideId  Ride identifier
     * @param message Serialized GeoJSON payload
     */
    public Mono<Void> bufferMessage(String rideId, String message) {
        String key = KEY_PREFIX + rideId;
        return redisTemplate.opsForList().rightPush(key, message)
                .then(redisTemplate.expire(key, MESSAGE_TTL))
                .doOnSuccess(v -> log.debug("📦 Buffered message for ride {} (offline)", rideId))
                .then();
    }

    /**
     * Flush all pending messages for a reconnecting client.
     *
     * @param rideId Ride identifier
     * @return Flux of pending messages (oldest first)
     */
    public Flux<String> flushPendingMessages(String rideId) {
        String key = KEY_PREFIX + rideId;
        return redisTemplate.opsForList().range(key, 0, -1)
                .doOnComplete(() -> redisTemplate.delete(key).subscribe())
                .doOnSubscribe(s -> log.info("🔄 Flushing pending messages for ride {}", rideId));
    }
}
