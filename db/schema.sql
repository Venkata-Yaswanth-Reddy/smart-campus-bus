-- Smart Campus Bus Management System — PostgreSQL Schema (Supabase)
-- Synced with Migration 001: Shared Master Stops, INBOUND/OUTBOUND Routes & Trips,
-- Replacement Bus metadata, and Refundable Daily Boarding Cap (1 IN + 1 OUT).

CREATE TABLE stops (
    id BIGSERIAL PRIMARY KEY,
    stop_name VARCHAR(120) UNIQUE NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    default_geofence_radius_m INT NOT NULL DEFAULT 150,
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE routes (
    id BIGSERIAL PRIMARY KEY,
    route_code VARCHAR(30) UNIQUE NOT NULL,
    route_name VARCHAR(120) NOT NULL,
    direction VARCHAR(20) NOT NULL DEFAULT 'INBOUND'
        CHECK (direction IN ('INBOUND', 'OUTBOUND')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE route_stops (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id) ON DELETE CASCADE,
    stop_id BIGINT NOT NULL REFERENCES stops(id),
    stop_order INT NOT NULL,
    geofence_radius_m INT NOT NULL DEFAULT 150,
    scheduled_offset_min INT NOT NULL,
    UNIQUE (route_id, stop_order),
    CONSTRAINT uq_route_stops_route_stop UNIQUE (route_id, stop_id)
);

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    login_id VARCHAR(40) UNIQUE NOT NULL,           -- reg_no / driver_id / admin_id
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('STUDENT', 'DRIVER', 'ADMIN')),
    assigned_route_id BIGINT REFERENCES routes(id), -- legacy nullable column
    assigned_stop_id BIGINT REFERENCES stops(id),   -- stop-based access for STUDENT, NULL for DRIVER/ADMIN
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE otp_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    otp_hash VARCHAR(255) NOT NULL,
    purpose VARCHAR(30) NOT NULL CHECK (purpose IN ('LOGIN', 'FORGOT_PASSWORD', 'CHANGE_PASSWORD')),
    expires_at TIMESTAMPTZ NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE buses (
    id BIGSERIAL PRIMARY KEY,
    bus_number VARCHAR(30) UNIQUE NOT NULL,
    capacity INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'MAINTENANCE'))
);

CREATE TABLE trips (
    id BIGSERIAL PRIMARY KEY,
    route_id BIGINT NOT NULL REFERENCES routes(id),
    bus_id BIGINT NOT NULL REFERENCES buses(id),
    driver_id BIGINT NOT NULL REFERENCES users(id),
    trip_date DATE NOT NULL,
    scheduled_start_time TIME NOT NULL,
    direction VARCHAR(20) NOT NULL
        CONSTRAINT chk_trips_direction CHECK (direction IN ('INBOUND', 'OUTBOUND')),
    is_replacement BOOLEAN NOT NULL DEFAULT FALSE,
    replaced_trip_id BIGINT REFERENCES trips(id),
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED'
        CHECK (status IN ('SCHEDULED', 'BOARDING', 'IN_TRANSIT', 'COMPLETED', 'CANCELLED')),
    signal_status VARCHAR(20) NOT NULL DEFAULT 'OK'
        CHECK (signal_status IN ('OK', 'SIGNAL_LOST')),
    incident_flag VARCHAR(20) NOT NULL DEFAULT 'NONE'
        CHECK (incident_flag IN ('NONE', 'TRAFFIC_DELAY', 'BREAKDOWN', 'DIVERTED')),
    incident_note VARCHAR(255),
    qr_secret VARCHAR(128) NOT NULL,
    last_lat DOUBLE PRECISION,
    last_lng DOUBLE PRECISION,
    last_ping_at TIMESTAMPTZ,
    last_reached_stop_order INT NOT NULL DEFAULT 0,
    current_delay_min INT NOT NULL DEFAULT 0
);

CREATE TABLE trip_stop_logs (
    id BIGSERIAL PRIMARY KEY,
    trip_id BIGINT NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    stop_id BIGINT NOT NULL REFERENCES route_stops(id),
    stop_order INT NOT NULL,
    reached_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    source VARCHAR(20) NOT NULL CHECK (source IN ('AUTO_GPS', 'MANUAL_DRIVER')),
    UNIQUE (trip_id, stop_id)
);

CREATE TABLE boarding_logs (
    id BIGSERIAL PRIMARY KEY,
    trip_id BIGINT NOT NULL REFERENCES trips(id) ON DELETE CASCADE,
    student_id BIGINT NOT NULL REFERENCES users(id),
    trip_date DATE NOT NULL,
    direction VARCHAR(20) NOT NULL
        CONSTRAINT chk_boarding_logs_direction CHECK (direction IN ('INBOUND', 'OUTBOUND')),
    method VARCHAR(20) NOT NULL CHECK (method IN ('QR_SCAN', 'MANUAL_ID_CHECK')),
    override_reason VARCHAR(120),
    boarded_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    voided BOOLEAN NOT NULL DEFAULT FALSE,
    voided_at TIMESTAMPTZ,
    void_reason VARCHAR(160),
    UNIQUE (trip_id, student_id)
);

CREATE TABLE announcements (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(160) NOT NULL,
    body TEXT NOT NULL,
    route_id BIGINT REFERENCES routes(id),          -- NULL = global announcement
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL' CHECK (priority IN ('NORMAL', 'URGENT')),
    created_by BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ
);

-- Indexes & Partial Unique Constraints
CREATE UNIQUE INDEX uq_stops_name_lower ON stops (LOWER(TRIM(stop_name)));
CREATE INDEX idx_route_stops_route_order ON route_stops(route_id, stop_order);
CREATE INDEX idx_route_stops_stop_id ON route_stops(stop_id);
CREATE INDEX idx_users_assigned_stop ON users(assigned_stop_id);
CREATE INDEX idx_otp_tokens_user_purpose ON otp_tokens(user_id, purpose, used);
CREATE INDEX idx_trips_date_status ON trips(trip_date, status);
CREATE INDEX idx_trips_route_date ON trips(route_id, trip_date);
CREATE INDEX idx_trips_replaced_trip ON trips(replaced_trip_id);
CREATE UNIQUE INDEX uq_active_boarding_student_day_dir
    ON boarding_logs (student_id, trip_date, direction)
    WHERE voided = FALSE;
CREATE INDEX idx_boarding_logs_trip ON boarding_logs(trip_id);
CREATE INDEX idx_boarding_logs_trip_active ON boarding_logs(trip_id, voided);
CREATE INDEX idx_boarding_logs_student_date ON boarding_logs(student_id, trip_date);
CREATE INDEX idx_announcements_route_created ON announcements(route_id, created_at DESC);