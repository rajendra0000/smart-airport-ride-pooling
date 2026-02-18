package com.smartairport.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Idempotency Filter — prevents duplicate ride creation on flaky airport networks.
 * <p>
 * Intercepts {@code POST /v1/rides} requests and checks the {@code X-Idempotency-Key}
 * header against Redis. If the key already exists, returns the cached {@code 202 Accepted}
 * response. Otherwise, proceeds with the request and caches the response.
 * <p>
 * TTL: 24 hours (86400 seconds).
 */
@Component
public class IdempotencyFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyFilter.class);
    private static final String IDEMPOTENCY_HEADER = "X-Idempotency-Key";
    private static final String RIDES_PATH = "/v1/rides";

    private final ReactiveStringRedisTemplate redisTemplate;
    private final Duration ttl;

    public IdempotencyFilter(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${gateway.idempotency.ttl-seconds:86400}") long ttlSeconds) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofSeconds(ttlSeconds);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        // Only intercept POST /v1/rides
        if (!isCreateRideRequest(exchange)) {
            return chain.filter(exchange);
        }

        String idempotencyKey = exchange.getRequest().getHeaders().getFirst(IDEMPOTENCY_HEADER);

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            log.warn("⚠ Missing X-Idempotency-Key for POST /v1/rides");
            exchange.getResponse().setStatusCode(HttpStatus.BAD_REQUEST);
            byte[] body = "{\"error\":\"X-Idempotency-Key header is required for POST /v1/rides\"}"
                    .getBytes(StandardCharsets.UTF_8);
            DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
            exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return exchange.getResponse().writeWith(Mono.just(buffer));
        }

        String redisKey = "idempotency:" + idempotencyKey;

        return redisTemplate.opsForValue().get(redisKey)
                .flatMap(cachedResponse -> {
                    // Key exists — return cached 202 Accepted
                    log.info("🔄 Idempotency key {} already processed — returning cached 202",
                            idempotencyKey);
                    exchange.getResponse().setStatusCode(HttpStatus.ACCEPTED);
                    exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    byte[] body = cachedResponse.getBytes(StandardCharsets.UTF_8);
                    DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
                    return exchange.getResponse().writeWith(Mono.just(buffer));
                })
                .switchIfEmpty(
                    // Key doesn't exist — proceed and cache the response
                    redisTemplate.opsForValue()
                            .setIfAbsent(redisKey, "{\"status\":\"PROCESSING\"}", ttl)
                            .flatMap(wasSet -> {
                                if (Boolean.FALSE.equals(wasSet)) {
                                    // Race condition: another request just set it
                                    log.info("🔄 Concurrent duplicate detected for key {}", idempotencyKey);
                                    exchange.getResponse().setStatusCode(HttpStatus.ACCEPTED);
                                    byte[] body = "{\"status\":\"PROCESSING\"}"
                                            .getBytes(StandardCharsets.UTF_8);
                                    DataBuffer buf = exchange.getResponse().bufferFactory().wrap(body);
                                    return exchange.getResponse().writeWith(Mono.just(buf));
                                }

                                log.info("✅ Processing new idempotency key: {}", idempotencyKey);
                                // Proceed with the original request
                                return chain.filter(exchange)
                                        .then(Mono.defer(() -> {
                                            // Update Redis with the actual response status
                                            String responseBody = "{\"status\":\"CREATED\",\"httpStatus\":"
                                                    + exchange.getResponse().getStatusCode().value() + "}";
                                            return redisTemplate.opsForValue()
                                                    .set(redisKey, responseBody, ttl)
                                                    .then();
                                        }));
                            })
                );
    }

    private boolean isCreateRideRequest(ServerWebExchange exchange) {
        return exchange.getRequest().getMethod() == HttpMethod.POST
                && exchange.getRequest().getURI().getPath().equals(RIDES_PATH);
    }

    @Override
    public int getOrder() {
        return -1;  // After JWT auth, before routing
    }
}
