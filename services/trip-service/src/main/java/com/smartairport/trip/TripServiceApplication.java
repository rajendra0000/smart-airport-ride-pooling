package com.smartairport.trip;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Trip Management Service — Ride Lifecycle State Machine.
 * <p>
 * Manages ride state transitions (REQUESTED → MATCHED → ARRIVED → IN_PROGRESS → COMPLETED)
 * with saga orchestration for cross-service compensation (e.g., payment failures).
 */
@SpringBootApplication
public class TripServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(TripServiceApplication.class, args);
    }
}
