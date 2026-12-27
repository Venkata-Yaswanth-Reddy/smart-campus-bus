-- Run AFTER db/schema.sql in Supabase SQL Editor.
-- Supabase typically installs pgcrypto under the "extensions" schema.
CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- 1. Shared Master Stops (approximate sample coordinates; verify on Maps before road testing)
INSERT INTO stops (stop_name, latitude, longitude, default_geofence_radius_m)
VALUES
    ('Benz Circle',      16.4997, 80.6561, 150),
    ('Varadhi',          16.4926, 80.6164, 150),
    ('Tadepalli',        16.4733, 80.6063, 150),
    ('Mangalagiri',      16.4307, 80.5681, 150),
    ('Mandadam',         16.5170, 80.5140, 150),
    ('Campus Main Gate', 16.4971, 80.4992, 150);

-- 2. Sample Directional Routes (INBOUND + OUTBOUND)
INSERT INTO routes (route_code, route_name, direction)
VALUES
    ('VJA-01-AM',  'Vijayawada Benz Circle -> Campus (Morning)', 'INBOUND'),
    ('VJA-01-OUT', 'Campus -> Vijayawada Benz Circle (Evening)', 'OUTBOUND');

-- 3. Attach Master Stops to Routes
INSERT INTO route_stops (route_id, stop_id, stop_order, geofence_radius_m, scheduled_offset_min)
SELECT r.id, s.id, v.stop_order, 150, v.offset_min
FROM routes r
CROSS JOIN (VALUES
    ('Benz Circle',      1,  0),
    ('Varadhi',          2, 12),
    ('Tadepalli',        3, 20),
    ('Mangalagiri',      4, 32),
    ('Mandadam',         5, 48),
    ('Campus Main Gate', 6, 60)
) AS v(stop_name, stop_order, offset_min)
JOIN stops s ON s.stop_name = v.stop_name
WHERE r.route_code = 'VJA-01-AM';

INSERT INTO route_stops (route_id, stop_id, stop_order, geofence_radius_m, scheduled_offset_min)
SELECT r.id, s.id, v.stop_order, 150, v.offset_min
FROM routes r
CROSS JOIN (VALUES
    ('Campus Main Gate', 1,  0),
    ('Mandadam',         2, 12),
    ('Mangalagiri',      3, 28),
    ('Tadepalli',        4, 40),
    ('Varadhi',          5, 48),
    ('Benz Circle',      6, 60)
) AS v(stop_name, stop_order, offset_min)
JOIN stops s ON s.stop_name = v.stop_name
WHERE r.route_code = 'VJA-01-OUT';

-- 4. Sample Bus
INSERT INTO buses (bus_number, capacity, status)
VALUES ('AP-39-TB-1001', 50, 'ACTIVE');

-- 5. Seed Users (Password for all dev accounts: Pass@123)
-- Swap placeholder emails with real team emails when testing SMTP delivery.
INSERT INTO users (login_id, full_name, email, password_hash, role, assigned_route_id, assigned_stop_id)
VALUES
(
    'ADMIN01',
    'Transport Admin',
    'admin.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'ADMIN',
    NULL,
    NULL
),
(
    'DRV001',
    'Ramesh Kumar',
    'driver01.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'DRIVER',
    NULL,
    NULL
),
(
    '25BCE0001',
    'Ananya Sharma',
    'student1.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'STUDENT',
    NULL,
    (SELECT id FROM stops WHERE stop_name = 'Benz Circle')
),
(
    '25BCE0002',
    'Karthik Reddy',
    'student2.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'STUDENT',
    NULL,
    (SELECT id FROM stops WHERE stop_name = 'Tadepalli')
),
(
    '25BCE0003',
    'Sneha Rao',
    'student3.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'STUDENT',
    NULL,
    (SELECT id FROM stops WHERE stop_name = 'Mangalagiri')
);

-- 6. Sample Today's Trip
INSERT INTO trips (route_id, bus_id, driver_id, trip_date, scheduled_start_time, direction, status, qr_secret)
VALUES (
    (SELECT id FROM routes WHERE route_code = 'VJA-01-AM'),
    (SELECT id FROM buses WHERE bus_number = 'AP-39-TB-1001'),
    (SELECT id FROM users WHERE login_id = 'DRV001'),
    CURRENT_DATE,
    '07:30:00',
    'INBOUND',
    'SCHEDULED',
    encode(extensions.gen_random_bytes(32), 'hex')
);

-- 7. Sample Global Announcement
INSERT INTO announcements (title, body, route_id, priority, created_by)
VALUES (
    'Morning Departure Reminder',
    'All Day Scholars are requested to reach their boarding point 5 minutes before scheduled departure.',
    NULL,
    'NORMAL',
    (SELECT id FROM users WHERE login_id = 'ADMIN01')
);