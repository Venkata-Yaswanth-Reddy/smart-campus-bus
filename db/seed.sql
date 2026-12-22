-- Run AFTER db/schema.sql in Supabase SQL Editor.
-- Supabase typically installs pgcrypto under the "extensions" schema.
CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

-- 1. Sample Morning Route
INSERT INTO routes (route_code, route_name)
VALUES ('VJA-01-AM', 'Vijayawada Benz Circle -> Campus (Morning)');

-- 2. Ordered Stops (approximate sample coordinates; verify on Maps before road testing)
INSERT INTO route_stops (route_id, stop_name, stop_order, latitude, longitude, geofence_radius_m, scheduled_offset_min)
SELECT id, v.stop_name, v.stop_order, v.lat, v.lng, 150, v.offset_min
FROM routes
CROSS JOIN (VALUES
    ('Benz Circle',     1, 16.4997, 80.6561,  0),
    ('Varadhi',         2, 16.4926, 80.6164, 12),
    ('Tadepalli',       3, 16.4733, 80.6063, 20),
    ('Mangalagiri',     4, 16.4307, 80.5681, 32),
    ('Mandadam',        5, 16.5170, 80.5140, 48),
    ('Campus Main Gate',6, 16.4971, 80.4992, 60)
) AS v(stop_name, stop_order, lat, lng, offset_min)
WHERE route_code = 'VJA-01-AM';

-- 3. Sample Bus
INSERT INTO buses (bus_number, capacity, status)
VALUES ('AP-39-TB-1001', 50, 'ACTIVE');

-- 4. Seed Users (Password for all dev accounts: Pass@123)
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
    (SELECT id FROM routes WHERE route_code = 'VJA-01-AM'),
    (SELECT rs.id FROM route_stops rs JOIN routes r ON rs.route_id = r.id WHERE r.route_code = 'VJA-01-AM' AND rs.stop_order = 1)
),
(
    '25BCE0002',
    'Karthik Reddy',
    'student2.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'STUDENT',
    (SELECT id FROM routes WHERE route_code = 'VJA-01-AM'),
    (SELECT rs.id FROM route_stops rs JOIN routes r ON rs.route_id = r.id WHERE r.route_code = 'VJA-01-AM' AND rs.stop_order = 3)
),
(
    '25BCE0003',
    'Sneha Rao',
    'student3.dev@campusbus.local',
    extensions.crypt('Pass@123', extensions.gen_salt('bf', 10)),
    'STUDENT',
    (SELECT id FROM routes WHERE route_code = 'VJA-01-AM'),
    (SELECT rs.id FROM route_stops rs JOIN routes r ON rs.route_id = r.id WHERE r.route_code = 'VJA-01-AM' AND rs.stop_order = 4)
);

-- 5. Sample Today's Trip
INSERT INTO trips (route_id, bus_id, driver_id, trip_date, scheduled_start_time, status, qr_secret)
VALUES (
    (SELECT id FROM routes WHERE route_code = 'VJA-01-AM'),
    (SELECT id FROM buses WHERE bus_number = 'AP-39-TB-1001'),
    (SELECT id FROM users WHERE login_id = 'DRV001'),
    CURRENT_DATE,
    '07:30:00',
    'SCHEDULED',
    encode(extensions.gen_random_bytes(32), 'hex')
);

-- 6. Sample Global Announcement
INSERT INTO announcements (title, body, route_id, priority, created_by)
VALUES (
    'Morning Departure Reminder',
    'All Day Scholars are requested to reach their boarding point 5 minutes before scheduled departure.',
    NULL,
    'NORMAL',
    (SELECT id FROM users WHERE login_id = 'ADMIN01')
);