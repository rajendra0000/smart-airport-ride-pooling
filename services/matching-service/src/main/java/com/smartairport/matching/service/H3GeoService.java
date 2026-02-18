package com.smartairport.matching.service;

import com.uber.h3core.H3Core;
import com.uber.h3core.util.LatLng;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;

/**
 * H3 Geospatial Indexing Service.
 * <p>
 * Wraps the Uber H3 library to convert lat/lon coordinates to H3 hexagonal
 * grid indices and compute k-ring neighborhoods for spatial proximity searches.
 * <p>
 * Default resolution: 9 (~174m edge length, ideal for ride pickup matching)
 */
@Service
public class H3GeoService {

    private static final Logger log = LoggerFactory.getLogger(H3GeoService.class);

    private final H3Core h3Core;

    public H3GeoService() throws IOException {
        this.h3Core = H3Core.newInstance();
        log.info("✅ H3Core initialized successfully");
    }

    // Visible for testing
    H3GeoService(H3Core h3Core) {
        this.h3Core = h3Core;
    }

    /**
     * Converts a lat/lon coordinate to an H3 index at the specified resolution.
     *
     * @param latitude   Latitude in decimal degrees
     * @param longitude  Longitude in decimal degrees
     * @param resolution H3 resolution (0-15, typically 9 for ride matching)
     * @return H3 index as a long
     */
    public long latLonToH3(double latitude, double longitude, int resolution) {
        return h3Core.latLngToCell(latitude, longitude, resolution);
    }

    /**
     * Gets the k-ring (hexagonal disk) of H3 cells around a center cell.
     * k=1 returns the center cell plus its 6 immediate neighbors (7 cells total).
     *
     * @param h3Index Center H3 cell index
     * @param k       Ring distance (typically 1 for nearby driver search)
     * @return List of H3 indices in the k-ring
     */
    public List<Long> getKRing(long h3Index, int k) {
        return h3Core.gridDisk(h3Index, k);
    }

    /**
     * Returns the center coordinates of an H3 cell.
     *
     * @param h3Index H3 cell index
     * @return LatLng center point
     */
    public LatLng h3ToLatLon(long h3Index) {
        return h3Core.cellToLatLng(h3Index);
    }

    /**
     * Checks if two coordinates are in the same H3 cell or neighboring cells (k-ring).
     *
     * @param lat1       First point latitude
     * @param lon1       First point longitude
     * @param lat2       Second point latitude
     * @param lon2       Second point longitude
     * @param resolution H3 resolution
     * @param k          Ring distance
     * @return true if the second point is within k-ring of the first
     */
    public boolean isWithinKRing(double lat1, double lon1, double lat2, double lon2,
                                  int resolution, int k) {
        long cell1 = latLonToH3(lat1, lon1, resolution);
        long cell2 = latLonToH3(lat2, lon2, resolution);
        List<Long> ring = getKRing(cell1, k);
        return ring.contains(cell2);
    }
}
