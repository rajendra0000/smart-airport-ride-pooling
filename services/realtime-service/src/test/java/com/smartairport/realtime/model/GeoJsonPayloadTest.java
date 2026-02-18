package com.smartairport.realtime.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link GeoJsonPayload}.
 */
class GeoJsonPayloadTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Factory creates valid GeoJSON Point with [lon, lat] ordering")
    void factoryMethod_correctCoordinateOrder() {
        GeoJsonPayload payload = GeoJsonPayload.of("driver-123", 37.6213, -122.3790, 120.0, "2026-02-17T00:00:00Z");

        assertEquals("Point", payload.type());
        assertEquals(-122.3790, payload.coordinates()[0], 0.0001);  // longitude first
        assertEquals(37.6213, payload.coordinates()[1], 0.0001);    // latitude second
        assertEquals(120.0, payload.bearing());
        assertEquals("driver-123", payload.driverId());
    }

    @Test
    @DisplayName("GeoJSON serializes to correct JSON format")
    void serialization_correctFormat() throws Exception {
        GeoJsonPayload payload = GeoJsonPayload.of("d1", 37.0, -122.0, 90.0, "2026-02-17T00:00:00Z");
        String json = objectMapper.writeValueAsString(payload);

        // Verify JSON structure
        assertTrue(json.contains("\"type\":\"Point\""));
        assertTrue(json.contains("\"bearing\":90.0"));
        assertTrue(json.contains("\"driverId\":\"d1\""));
        assertTrue(json.contains("\"coordinates\":[-122.0,37.0]"));
    }

    @Test
    @DisplayName("Coordinates array has exactly 2 elements")
    void coordinatesArray_hasTwoElements() {
        GeoJsonPayload payload = GeoJsonPayload.of("d1", 0.0, 0.0, 0.0, "t");
        assertEquals(2, payload.coordinates().length);
    }
}
