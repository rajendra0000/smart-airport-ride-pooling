package com.smartairport.geospatial.controller;

import com.smartairport.geospatial.model.DriverLocationUpdate;
import com.smartairport.geospatial.service.DriverLocationIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Driver Location Controller — high-throughput ingestion endpoint.
 * <p>
 * Endpoint: {@code POST /v1/drivers/location}
 * <p>
 * Called by driver mobile apps at high frequency (every 3-5 seconds per driver).
 * Must handle 10k+ drivers concurrently.
 */
@RestController
@RequestMapping("/v1/drivers")
public class DriverLocationController {

    private static final Logger log = LoggerFactory.getLogger(DriverLocationController.class);

    private final DriverLocationIngestionService ingestionService;

    public DriverLocationController(DriverLocationIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    /**
     * POST /v1/drivers/location — Ingest a driver location ping.
     * Returns 202 Accepted (fire-and-forget semantics for throughput).
     */
    @PostMapping("/location")
    public ResponseEntity<Void> updateLocation(@RequestBody DriverLocationUpdate update) {
        ingestionService.ingest(update);
        return ResponseEntity.accepted().build();
    }
}
