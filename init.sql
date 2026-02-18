-- =============================================================
-- Smart Airport Ride Pooling — Database Initialization
-- =============================================================

-- 1. Extensions
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 2. Safe Enum Creation
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'vehicle_type') THEN
        CREATE TYPE vehicle_type AS ENUM ('SEDAN', 'SUV', 'VAN');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'ride_status') THEN
        CREATE TYPE ride_status AS ENUM ('REQUESTED', 'MATCHING', 'ASSIGNED', 'ARRIVED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED', 'PAYMENT_FAILED');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'service_type') THEN
        CREATE TYPE service_type AS ENUM ('STANDARD', 'POOL');
    END IF;

    -- Ensure the one we fixed earlier exists too, just in case
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'vehicletypeenum') THEN
        CREATE TYPE vehicletypeenum AS ENUM ('ECONOMY', 'COMFORT', 'LUXURY', 'VAN');
    END IF;
END $$;

-- 3. Vehicles Table
CREATE TABLE IF NOT EXISTS vehicles (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    driver_name     VARCHAR(255)        NOT NULL,
    license_plate   VARCHAR(20)         NOT NULL UNIQUE,
    vehicle_type    vehicle_type        NOT NULL,
    seats           INT                 NOT NULL,
    trunk_capacity_tcu INT             NOT NULL,
    is_available    BOOLEAN             NOT NULL DEFAULT TRUE,
    last_location   GEOGRAPHY(POINT, 4326),
    last_ping_at    TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_vehicles_last_location ON vehicles USING GIST (last_location);
CREATE INDEX IF NOT EXISTS idx_vehicles_available ON vehicles (is_available) WHERE is_available = TRUE;

-- 4. Rides Table (Partitioned)
CREATE TABLE IF NOT EXISTS rides (
    id              UUID                NOT NULL DEFAULT uuid_generate_v4(),
    rider_name      VARCHAR(255)        NOT NULL,
    rider_phone     VARCHAR(20),
    pickup_location GEOGRAPHY(POINT, 4326) NOT NULL,
    dropoff_location GEOGRAPHY(POINT, 4326) NOT NULL,
    passengers      INT                 NOT NULL,
    luggage_tcu     INT                 NOT NULL DEFAULT 0,
    service_type    service_type        NOT NULL DEFAULT 'STANDARD',
    status          ride_status         NOT NULL DEFAULT 'REQUESTED',
    vehicle_id      UUID,
    fare_amount     DECIMAL(10, 2),
    surge_multiplier DECIMAL(4, 2)      DEFAULT 1.00,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    completed_at    TIMESTAMP WITH TIME ZONE,
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

-- 5. Partitions (Crucial for your assignment requirements)
CREATE TABLE IF NOT EXISTS rides_2026_01 PARTITION OF rides FOR VALUES FROM ('2026-01-01') TO ('2026-02-01');
CREATE TABLE IF NOT EXISTS rides_2026_02 PARTITION OF rides FOR VALUES FROM ('2026-02-01') TO ('2026-03-01');
CREATE TABLE IF NOT EXISTS rides_2026_03 PARTITION OF rides FOR VALUES FROM ('2026-03-01') TO ('2026-04-01');
-- (Add more months if needed)

-- 6. Events Table
CREATE TABLE IF NOT EXISTS ride_events (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    ride_id         UUID                NOT NULL,
    ride_created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    from_status     ride_status,
    to_status       ride_status         NOT NULL,
    event_data      JSONB,
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

-- 7. Seed Data (Drivers for the Demo)
INSERT INTO vehicles (id, driver_name, license_plate, vehicle_type, seats, trunk_capacity_tcu, is_available, last_location)
VALUES
    (uuid_generate_v4(), 'Ahmed Khan',     'DL-01-AB-1234', 'SEDAN', 4, 100, TRUE, ST_SetSRID(ST_MakePoint(77.0946, 28.5530), 4326)::geography),
    (uuid_generate_v4(), 'Priya Sharma',   'DL-02-CD-5678', 'SUV',   6, 250, TRUE, ST_SetSRID(ST_MakePoint(77.1010, 28.5560), 4326)::geography)
ON CONFLICT (license_plate) DO NOTHING;

DO $$ BEGIN RAISE NOTICE '✅ Smart Airport Ride Pooling DB initialized.'; END $$;