package com.smartairport.realtime.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * GeoJSON Point payload — pushed to WebSocket clients.
 * <p>
 * Format: {@code { "type": "Point", "coordinates": [lon, lat], "bearing": 120 }}
 * <p>
 * Follows the GeoJSON specification (RFC 7946) with a custom {@code bearing} extension.
 */
public record GeoJsonPayload(
        @JsonProperty("type") String type,
        @JsonProperty("coordinates") double[] coordinates,
        @JsonProperty("bearing") double bearing,
        @JsonProperty("driverId") String driverId,
        @JsonProperty("timestamp") String timestamp
) {
    /**
     * Factory method to create a GeoJSON Point from driver location data.
     *
     * @param driverId  Driver identifier
     * @param latitude  WGS84 latitude
     * @param longitude WGS84 longitude
     * @param bearing   Heading in degrees (0–360)
     * @param timestamp ISO-8601 timestamp
     * @return GeoJSON Point payload
     */
    public static GeoJsonPayload of(String driverId, double latitude, double longitude,
                                     double bearing, String timestamp) {
        return new GeoJsonPayload(
                "Point",
                new double[]{longitude, latitude},  // GeoJSON: [lon, lat]
                bearing,
                driverId,
                timestamp
        );
    }
}
