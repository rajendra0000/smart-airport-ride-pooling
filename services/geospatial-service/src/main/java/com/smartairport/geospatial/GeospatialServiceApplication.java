package com.smartairport.geospatial;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;

/**
 * Geospatial Service — Driver Location Ingestion.
 * <p>
 * Ingests high-velocity driver location pings, updates Redis GEO keys,
 * and publishes to Kafka topic driver.location for downstream consumers.
 */
@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
public class GeospatialServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GeospatialServiceApplication.class, args);
    }
}
