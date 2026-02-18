package com.smartairport.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * API Gateway — Ingress Controller.
 * <p>
 * Handles JWT validation (RS256), rate limiting (10 req/sec/IP via Redis Token Bucket),
 * and idempotency filtering (X-Idempotency-Key) for POST endpoints.
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
