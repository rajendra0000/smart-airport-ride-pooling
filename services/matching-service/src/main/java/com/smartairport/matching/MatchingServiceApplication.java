package com.smartairport.matching;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Matching Service — Batched Window Matching Engine.
 * <p>
 * Pools ride requests into 30-second windows and performs bipartite matching
 * using H3 geospatial indexing with Redlock-based concurrency control.
 * //-Dspring.profiles.active=seeder
 */
@SpringBootApplication
@EnableJpaRepositories(basePackages = "com.smartairport.matching.repository")
@EntityScan(basePackages = "com.smartairport.matching.entity")
@EnableScheduling
@ComponentScan(basePackages = {"com.smartairport.matching", "com.smartairport.shared"})
public class MatchingServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MatchingServiceApplication.class, args);
    }
}
