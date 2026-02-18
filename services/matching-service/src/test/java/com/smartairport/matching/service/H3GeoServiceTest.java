package com.smartairport.matching.service;

import com.uber.h3core.util.LatLng;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link H3GeoService}.
 * Tests H3 index conversion and k-ring neighborhood calculations.
 */
class H3GeoServiceTest {

    private H3GeoService h3GeoService;

    // SFO Airport coordinates
    private static final double SFO_LAT = 37.6213;
    private static final double SFO_LON = -122.3790;

    @BeforeEach
    void setUp() throws Exception {
        h3GeoService = new H3GeoService();
    }

    @Test
    @DisplayName("Convert SFO lat/lon to H3 index at resolution 9")
    void latLonToH3ReturnsValidIndex() {
        long h3Index = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);

        assertNotEquals(0, h3Index, "H3 index should not be zero");
        assertTrue(h3Index > 0, "H3 index should be positive");
    }

    @Test
    @DisplayName("Same coordinates produce same H3 index")
    void sameCoordinatesSameIndex() {
        long index1 = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        long index2 = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);

        assertEquals(index1, index2);
    }

    @Test
    @DisplayName("Different coordinates produce different H3 indices")
    void differentCoordinatesDifferentIndices() {
        long sfoIndex = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        // Downtown SF — significantly different location
        long sfIndex = h3GeoService.latLonToH3(37.7749, -122.4194, 9);

        assertNotEquals(sfoIndex, sfIndex);
    }

    @Test
    @DisplayName("k-ring(0) returns only the center cell")
    void kRingZeroReturnsCenterOnly() {
        long h3Index = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        List<Long> ring = h3GeoService.getKRing(h3Index, 0);

        assertEquals(1, ring.size());
        assertEquals(h3Index, ring.get(0));
    }

    @Test
    @DisplayName("k-ring(1) returns 7 cells (center + 6 neighbors)")
    void kRingOneReturnsSeven() {
        long h3Index = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        List<Long> ring = h3GeoService.getKRing(h3Index, 1);

        assertEquals(7, ring.size());
        assertTrue(ring.contains(h3Index), "k-ring should contain the center cell");
    }

    @Test
    @DisplayName("k-ring(2) returns 19 cells")
    void kRingTwoReturnsNineteen() {
        long h3Index = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        List<Long> ring = h3GeoService.getKRing(h3Index, 2);

        assertEquals(19, ring.size());
    }

    @Test
    @DisplayName("H3 to lat/lon roundtrip returns close coordinates")
    void h3ToLatLonRoundTrip() {
        long h3Index = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);
        LatLng center = h3GeoService.h3ToLatLon(h3Index);

        // Within ~200m at resolution 9
        assertEquals(SFO_LAT, center.lat, 0.005, "Latitude should be close to original");
        assertEquals(SFO_LON, center.lng, 0.005, "Longitude should be close to original");
    }

    @Test
    @DisplayName("Nearby points are within k-ring(1)")
    void nearbyPointsWithinKRing() {
        // Point ~100m away from SFO
        boolean isNearby = h3GeoService.isWithinKRing(
                SFO_LAT, SFO_LON,
                SFO_LAT + 0.001, SFO_LON + 0.001,
                9, 1
        );

        assertTrue(isNearby, "Points ~100m apart should be within k-ring(1) at resolution 9");
    }

    @Test
    @DisplayName("Distant points are NOT within k-ring(1)")
    void distantPointsNotWithinKRing() {
        // Downtown SF — ~20km from SFO
        boolean isNearby = h3GeoService.isWithinKRing(
                SFO_LAT, SFO_LON,
                37.7749, -122.4194,
                9, 1
        );

        assertFalse(isNearby, "Points ~20km apart should NOT be within k-ring(1) at resolution 9");
    }

    @Test
    @DisplayName("Higher resolution produces different index")
    void differentResolutionDifferentIndex() {
        long res7 = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 7);
        long res9 = h3GeoService.latLonToH3(SFO_LAT, SFO_LON, 9);

        assertNotEquals(res7, res9, "Different resolutions should produce different indices");
    }
}
