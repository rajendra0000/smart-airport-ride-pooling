package com.smartairport.shared.seeder;

import com.smartairport.shared.domain.VehicleType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;

import java.util.UUID;

/**
 * Seeds 50 drivers around San Francisco International Airport (SFO).
 * <p>
 * FIX: Maps Java 'SEDAN/SUV' to Postgres 'ECONOMY/COMFORT' to prevent Enum errors.
 * FIX: Uses correct casting ::vehicletypeenum
 */
@Component
@Profile("seeder")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final double SFO_LAT = 37.6213;
    private static final double SFO_LON = -122.3790;
    private static final double DELTA = 0.05;

    private static final int DRIVER_COUNT = 50;

    private final JdbcTemplate jdbcTemplate;

    public DataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        log.info("🚀 Seeding {} drivers around SFO ({}, {})...", DRIVER_COUNT, SFO_LAT, SFO_LON);

        VehicleType[] types = VehicleType.values();

        // FIX 1: Update SQL to use the correct Postgres Enum Type
        String sql = """
            INSERT INTO vehicles (id, driver_name, license_plate, vehicle_type, seats, trunk_capacity_tcu, is_available, last_location)
            VALUES (?, ?, ?, ?::vehicletypeenum, ?, ?, TRUE, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography)
            ON CONFLICT (license_plate) DO NOTHING
            """;

        for (int i = 1; i <= DRIVER_COUNT; i++) {
            VehicleType type = types[i % types.length];

            // FIX 2: Map Java Enum names (SEDAN/SUV) to new DB Enum values (ECONOMY/COMFORT)
            String dbTypeValue = mapToDbEnum(type.name());

            double lat = SFO_LAT + (Math.random() * 2 - 1) * DELTA;
            double lon = SFO_LON + (Math.random() * 2 - 1) * DELTA;
            String licensePlate = String.format("SFO-%s-%03d", type.name().substring(0, 3), i);
            String driverName = "Driver-" + i;

            jdbcTemplate.update(sql,
                    UUID.randomUUID(),
                    driverName,
                    licensePlate,
                    dbTypeValue, // Pass the mapped value (e.g. "ECONOMY")
                    type.getSeats(),
                    type.getTrunkCapacityTcu(),
                    lon,
                    lat
            );
        }

        log.info("✅ Seeding complete. {} drivers inserted.", DRIVER_COUNT);
    }

    // Helper to translate Java types to Postgres types
    private String mapToDbEnum(String javaType) {
        if ("SEDAN".equalsIgnoreCase(javaType)) return "ECONOMY";
        if ("SUV".equalsIgnoreCase(javaType)) return "COMFORT";
        if ("VAN".equalsIgnoreCase(javaType)) return "VAN";
        if ("LUXURY".equalsIgnoreCase(javaType)) return "LUXURY";
        return "ECONOMY"; // Default fallback
    }
}