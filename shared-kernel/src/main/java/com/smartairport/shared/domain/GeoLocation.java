package com.smartairport.shared.domain;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

/**
 * Immutable value object representing a WGS84 geographic coordinate.
 *
 * @param latitude  Latitude in decimal degrees (-90 to +90)
 * @param longitude Longitude in decimal degrees (-180 to +180)
 */
public record GeoLocation(
        @DecimalMin("-90.0") @DecimalMax("90.0")
        double latitude,

        @DecimalMin("-180.0") @DecimalMax("180.0")
        double longitude
) {
    /**
     * Formats the coordinate as a WKT POINT string for PostGIS insertion.
     * PostGIS convention: POINT(longitude latitude)
     */
    public String toWkt() {
        return String.format("SRID=4326;POINT(%f %f)", longitude, latitude);
    }

    /**
     * Converts to a GeoJSON-compatible coordinate array [lon, lat].
     */
    public double[] toGeoJsonCoordinates() {
        return new double[]{longitude, latitude};
    }

    @Override
    public String toString() {
        return String.format("GeoLocation[lat=%.6f, lon=%.6f]", latitude, longitude);
    }
}
