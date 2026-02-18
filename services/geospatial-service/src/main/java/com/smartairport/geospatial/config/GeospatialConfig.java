package com.smartairport.geospatial.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Geospatial configuration — binds YAML properties for Redis GEO key,
 * Kafka topic, and H3 resolution.
 */
@Configuration
@ConfigurationProperties(prefix = "geospatial")
public class GeospatialConfig {

    private String redisGeoKey = "driver:geo";
    private String kafkaTopic = "driver.location";
    private int h3Resolution = 9;

    public String getRedisGeoKey() { return redisGeoKey; }
    public void setRedisGeoKey(String redisGeoKey) { this.redisGeoKey = redisGeoKey; }

    public String getKafkaTopic() { return kafkaTopic; }
    public void setKafkaTopic(String kafkaTopic) { this.kafkaTopic = kafkaTopic; }

    public int getH3Resolution() { return h3Resolution; }
    public void setH3Resolution(int h3Resolution) { this.h3Resolution = h3Resolution; }
}
