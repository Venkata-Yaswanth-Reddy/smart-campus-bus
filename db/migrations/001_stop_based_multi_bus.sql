-- Migration 001: Shared Master Stops, INBOUND/OUTBOUND Routes & Trips,
-- Replacement Bus metadata, and Refundable Daily Boarding Cap (1 IN + 1 OUT).

BEGIN;

-- 1. Create master stops table and backfill deduplicated stops from route_stops
CREATE TABLE stops (
    id BIGSERIAL PRIMARY KEY,
    stop_name VARCHAR(120) UNIQUE NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    default_geofence_radius_m INT NOT NULL DEFAULT 150,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE UNIQUE INDEX uq_stops_name_lower ON stops (LOWER(TRIM(stop_name)));

INSERT INTO stops (stop_name, latitude, longitude, default_geofence_radius_m)
SELECT DISTINCT ON (LOWER(TRIM(stop_name)))
       TRIM(stop_name),
       latitude,
       longitude,
       geofence_radius_m
FROM route_stops
ORDER BY LOWER(TRIM(stop_name)), id ASC;

-- 2. Add direction to routes (separate INBOUND / OUTBOUND routes)
ALTER TABLE routes
    ADD COLUMN direction VARCHAR(20) NOT NULL DEFAULT 'INBOUND'
        CHECK (direction IN ('INBOUND', 'OUTBOUND'));

UPDATE routes
SET direction = 'OUTBOUND'
WHERE UPPER(route_code) LIKE '%-PM' OR UPPER(route_code) LIKE '%-OUT';

-- 3. Link route_stops to master stops
ALTER TABLE route_stops
    ADD COLUMN stop_id BIGINT REFERENCES stops(id);

UPDATE route_stops rs
SET stop_id = s.id
FROM stops s
WHERE LOWER(TRIM(rs.stop_name)) = LOWER(TRIM(s.stop_name));

ALTER TABLE route_stops
    ALTER COLUMN stop_id SET NOT NULL,
    ADD CONSTRAINT uq_route_stops_route_stop UNIQUE (route_id, stop_id);

CREATE INDEX idx_route_stops_stop_id ON route_stops(stop_id);

-- 4. Remap users.assigned_stop_id from route_stops(id) -> stops(id)
DO $$
DECLARE
    fk_name TEXT;
BEGIN
    SELECT tc.constraint_name INTO fk_name
    FROM information_schema.table_constraints tc
    JOIN information_schema.key_column_usage kcu
      ON tc.constraint_name = kcu.constraint_name
     AND tc.table_schema = kcu.table_schema
    WHERE tc.constraint_type = 'FOREIGN KEY'
      AND tc.table_schema = 'public'
      AND tc.table_name = 'users'
      AND kcu.column_name = 'assigned_stop_id';

    IF fk_name IS NOT NULL THEN
        EXECUTE format('ALTER TABLE public.users DROP CONSTRAINT %I', fk_name);
    END IF;
END $$;

UPDATE users u
SET assigned_stop_id = rs.stop_id
FROM route_stops rs
WHERE u.assigned_stop_id = rs.id;

ALTER TABLE users
    ADD CONSTRAINT users_assigned_stop_id_fkey
    FOREIGN KEY (assigned_stop_id) REFERENCES stops(id);

CREATE INDEX idx_users_assigned_stop ON users(assigned_stop_id);

-- 5. Remove duplicated stop coordinates/name from route_stops (stops is now single source of truth)
ALTER TABLE route_stops
    DROP COLUMN stop_name,
    DROP COLUMN latitude,
    DROP COLUMN longitude;

-- 6. Add direction & replacement tracking to trips
ALTER TABLE trips
    ADD COLUMN direction VARCHAR(20),
    ADD COLUMN is_replacement BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN replaced_trip_id BIGINT REFERENCES trips(id);

UPDATE trips t
SET direction = r.direction
FROM routes r
WHERE t.route_id = r.id;

ALTER TABLE trips
    ALTER COLUMN direction SET NOT NULL,
    ADD CONSTRAINT chk_trips_direction CHECK (direction IN ('INBOUND', 'OUTBOUND'));

CREATE INDEX idx_trips_route_date ON trips(route_id, trip_date);
CREATE INDEX idx_trips_replaced_trip ON trips(replaced_trip_id);

-- 7. Add refundable daily boarding fields + partial unique index (1 active IN + 1 active OUT per day)
ALTER TABLE boarding_logs
    ADD COLUMN trip_date DATE,
    ADD COLUMN direction VARCHAR(20),
    ADD COLUMN voided BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN voided_at TIMESTAMPTZ,
    ADD COLUMN void_reason VARCHAR(160);

UPDATE boarding_logs bl
SET trip_date = t.trip_date,
    direction = t.direction,
    voided = (t.status = 'CANCELLED'),
    voided_at = CASE WHEN t.status = 'CANCELLED' THEN NOW() ELSE NULL END,
    void_reason = CASE WHEN t.status = 'CANCELLED' THEN 'Trip cancelled' ELSE NULL END
FROM trips t
WHERE bl.trip_id = t.id;

ALTER TABLE boarding_logs
    ALTER COLUMN trip_date SET NOT NULL,
    ALTER COLUMN direction SET NOT NULL,
    ADD CONSTRAINT chk_boarding_logs_direction CHECK (direction IN ('INBOUND', 'OUTBOUND'));

CREATE UNIQUE INDEX uq_active_boarding_student_day_dir
    ON boarding_logs (student_id, trip_date, direction)
    WHERE voided = FALSE;

CREATE INDEX idx_boarding_logs_trip_active ON boarding_logs(trip_id, voided);
CREATE INDEX idx_boarding_logs_student_date ON boarding_logs(student_id, trip_date);

COMMIT;