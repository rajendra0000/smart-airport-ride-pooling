package com.smartairport.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Collections;

/**
 * Redis Token Bucket Rate Limiter — 10 req/sec per client IP.
 * <p>
 * Uses a Lua script for atomic token bucket operations in Redis.
 * Order: Highest priority (runs before JWT and idempotency).
 */
@Component
public class RateLimitingFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitingFilter.class);

    private final ReactiveStringRedisTemplate redisTemplate;
    private final int requestsPerSecond;
    private final int burstCapacity;

    /**
     * Lua script implementing the token bucket algorithm.
     * Atomically checks and decrements tokens, refilling at the configured rate.
     */
    private static final String TOKEN_BUCKET_SCRIPT = """
            local key = KEYS[1]
            local rate = tonumber(ARGV[1])
            local capacity = tonumber(ARGV[2])
            local now = tonumber(ARGV[3])
            local requested = 1
            
            local bucket = redis.call('hmget', key, 'tokens', 'last_refill')
            local tokens = tonumber(bucket[1])
            local last_refill = tonumber(bucket[2])
            
            if tokens == nil then
                tokens = capacity
                last_refill = now
            end
            
            local delta = math.max(0, now - last_refill)
            local refill = math.min(capacity, tokens + (delta * rate))
            
            if refill >= requested then
                local new_tokens = refill - requested
                redis.call('hmset', key, 'tokens', new_tokens, 'last_refill', now)
                redis.call('expire', key, 10)
                return 1
            else
                redis.call('hmset', key, 'tokens', refill, 'last_refill', now)
                redis.call('expire', key, 10)
                return 0
            end
            """;

    private final DefaultRedisScript<Long> redisScript;

    public RateLimitingFilter(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${gateway.rate-limit.requests-per-second:10}") int requestsPerSecond,
            @Value("${gateway.rate-limit.burst-capacity:20}") int burstCapacity) {
        this.redisTemplate = redisTemplate;
        this.requestsPerSecond = requestsPerSecond;
        this.burstCapacity = burstCapacity;
        this.redisScript = new DefaultRedisScript<>(TOKEN_BUCKET_SCRIPT, Long.class);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();

        // Skip rate limiting for docs, health, and Swagger UI paths
        if (path.startsWith("/v3/api-docs") ||
                path.startsWith("/swagger-ui") ||
                path.startsWith("/webjars") ||
                path.startsWith("/actuator")) {
            return chain.filter(exchange);
        }

        String clientIp = extractClientIp(exchange);
        String key = "rate_limit:" + clientIp;

        return redisTemplate.execute(
                redisScript,
                Collections.singletonList(key),
                java.util.List.of(
                        String.valueOf(requestsPerSecond),
                        String.valueOf(burstCapacity),
                        String.valueOf(Instant.now().getEpochSecond())
                )
        )
        .next()
        .defaultIfEmpty(0L)
        .flatMap(allowed -> {
            if (allowed == 1L) {
                return chain.filter(exchange);
            } else {
                log.warn("⚠ Rate limit exceeded for IP: {}", clientIp);
                exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                exchange.getResponse().getHeaders().add("X-RateLimit-Retry-After", "1");
                return exchange.getResponse().setComplete();
            }
        });
    }

    private String extractClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        var remoteAddress = exchange.getRequest().getRemoteAddress();
        return remoteAddress != null ? remoteAddress.getAddress().getHostAddress() : "unknown";
    }

    @Override
    public int getOrder() {
        return -3;  // Highest priority — rate limit before all other filters
    }
}
