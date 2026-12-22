# PROJECT_CONTRACT.md — Single Source of Truth

> **RULE FOR ALL TEAMMATES & AI AGENTS (ANTIGRAVITY):**
> Read this file before generating or editing code. Follow these exact names, enums, API paths, and folder boundaries. Do NOT edit protected shared files inside feature branches.

---

## 1. Locked Scope & Architecture

- **Users:** Day Scholars (`STUDENT`), Drivers (`DRIVER`), Transport Admins (`ADMIN`). No hosteller modules, no payment gateways, no live VTOP API.
- **3-Tier Boundary:** React talks **only** to Spring Boot REST APIs (`/api/**`). React must **never** connect directly to Supabase or import `@supabase/supabase-js`.
- **Database Safety:** `spring.jpa.hibernate.ddl-auto=validate` is mandatory. Schema changes go only in `db/schema.sql` via a dedicated PR.

### Tech Stack
- **Backend:** Java 25 (or agreed team target), Spring Boot (Maven), Spring Security (JWT), Spring Data JPA, Spring Mail, PostgreSQL (Supabase IPv4 Session Pooler).
- **Frontend:** React (Vite), `react-router-dom`, `axios`, Tailwind CSS, `lucide-react`, `leaflet` + `react-leaflet`, `html5-qrcode`.

---

## 2. Module Ownership & Protected Files

| Member | Backend Package | Frontend Folder | Scope |
|---|---|---|---|
| Member 1 | `com.campusbus.auth` | `src/features/auth` | Login, Email OTP (`LOGIN`, `FORGOT_PASSWORD`, `CHANGE_PASSWORD`), JWT filter, Profile/Password UI |
| Member 2 | `com.campusbus.admin` | `src/features/admin` | Student CSV/CRUD, Drivers, Buses, Routes & Stops, Daily Trips, Announcements, Student Home shell |
| Member 3 | `com.campusbus.boarding` | `src/features/boarding` | Trip state transitions, 30s HMAC Rotating QR, Student QR scanner, 2-step Manual `reg_no` + ID check, Override audit log |
| Member 4 | `com.campusbus.tracking` | `src/features/tracking` | GPS ping intake, forward-only Haversine geofencing, 1-Tap fallback, Delay ETA, `SIGNAL_LOST` scheduler, Incident alerts, Timeline/Map UI & Demo Simulator |

### Protected Files (Small Dedicated PRs Only)
- `db/schema.sql`, `PROJECT_CONTRACT.md`
- `backend/pom.xml`, `backend/src/main/resources/application.properties`
- `backend/src/main/java/com/campusbus/common/**` (Base JPA entities, global exception handler, security config)
- `frontend/package.json`, `frontend/src/App.jsx`, `frontend/src/api/client.js`

---

## 3. Exact Enums (Must Match DB Check Constraints)

- **UserRole:** `STUDENT`, `DRIVER`, `ADMIN`
- **OtpPurpose:** `LOGIN`, `FORGOT_PASSWORD`, `CHANGE_PASSWORD`
- **BusStatus:** `ACTIVE`, `MAINTENANCE`
- **TripStatus:** `SCHEDULED`, `BOARDING`, `IN_TRANSIT`, `COMPLETED`, `CANCELLED`
  - Allowed transitions: `SCHEDULED -> BOARDING -> IN_TRANSIT -> COMPLETED` (or `CANCELLED` from `SCHEDULED`/`BOARDING`)
- **SignalStatus:** `OK`, `SIGNAL_LOST`
- **IncidentFlag:** `NONE`, `TRAFFIC_DELAY`, `BREAKDOWN`, `DIVERTED`
- **StopLogSource:** `AUTO_GPS`, `MANUAL_DRIVER`
- **BoardingMethod:** `QR_SCAN`, `MANUAL_ID_CHECK`
- **AnnouncementPriority:** `NORMAL`, `URGENT`

---

## 4. JWT & Standard Error Format

### JWT Claims (Signed HS256, 7-day expiry)
- `sub`: `users.login_id`
- `userId`: `users.id` (Long)
- `role`: `STUDENT` | `DRIVER` | `ADMIN`
- Header: `Authorization: Bearer <token>`

### Standard Error Response JSON
```json
{
  "timestamp": "2026-12-22T08:15:00Z",
  "status": 400,
  "error": "INVALID_OTP",
  "message": "OTP is expired or incorrect."
}
```

---

## 5. Core Business Rules (Enforced in Spring Boot)

1. **Email OTP:** 6-digit numeric code, BCrypt-hashed in `otp_tokens`, 5-minute expiry, max 3 failed attempts, 60-second resend cooldown. Support `app.otp.dev-console-log=true` for local testing.
2. **Rotating Trip QR:** Available only when `trips.status == BOARDING`.
   - Window: `window = epochSeconds / 30`
   - Payload format: `<tripId>|<window>|<hmacSha256Hex>` signed with `trips.qr_secret`
   - Validation accepts `currentWindow` or `currentWindow - 1`.
   - Reject if student is inactive, assigned to a different route, or already present in `boarding_logs` for `trip_id`.
3. **Manual Verification Fallback:** Two-step flow only — Driver calls `/lookup?regNo=...` to view Student Full Name + Route and compare against physical ID card, then posts `/manual-board` with `overrideReason`.
4. **Hybrid Live Tracking:**
   - Ignore GPS pings when `accuracy > 100` meters.
   - Check Haversine distance **only** against stops where `stop_order > trips.last_reached_stop_order`.
   - Mark stop `REACHED` when distance `<= route_stops.geofence_radius_m` (default 150m).
   - Both `AUTO_GPS` and `MANUAL_DRIVER` must call the same ETA service: `current_delay_min = actual_time - (scheduled_start_time + scheduled_offset_min)`.
   - `@Scheduled(fixedRate = 60000)` sets `signal_status = SIGNAL_LOST` if an `IN_TRANSIT` trip has no ping or stop update for 3+ minutes.

---

## 6. Locked REST API Contract

### Auth (`com.campusbus.auth`)
| Method | Path | Access | Request / Notes |
|---|---|---|---|
| POST | `/api/auth/login/initiate` | Public | `{ loginId, password }` → emails OTP (`LOGIN`) |
| POST | `/api/auth/login/verify-otp` | Public | `{ loginId, otp }` → `{ token, user }` |
| POST | `/api/auth/password/forgot` | Public | `{ loginId }` → emails OTP (`FORGOT_PASSWORD`) |
| POST | `/api/auth/password/reset` | Public | `{ loginId, otp, newPassword }` |
| POST | `/api/auth/password/change-request` | Auth | Emails OTP (`CHANGE_PASSWORD`) to current user |
| POST | `/api/auth/password/change-confirm` | Auth | `{ otp, newPassword }` |
| GET | `/api/auth/me` | Auth | Returns logged-in user profile + assigned route/stop |

### Admin (`com.campusbus.admin`)
| Method | Path | Access | Notes |
|---|---|---|---|
| POST | `/api/admin/students/import-csv` | `ADMIN` | Multipart CSV: `login_id,full_name,email,route_code,stop_order` |
| GET/POST/PATCH | `/api/admin/students`, `/api/admin/drivers` | `ADMIN` | Manage users & `isActive` flag |
| GET/POST | `/api/admin/buses`, `/api/admin/routes`, `/api/admin/trips` | `ADMIN` | Fleet, ordered stops `(lat, lng)`, daily trip assignments |
| GET/POST/DELETE | `/api/admin/announcements` | `ADMIN` | Create global (`routeId: null`) or route-specific notices |
| GET | `/api/admin/trips/{tripId}/boardings` | `ADMIN` | List boardings; filter `?method=MANUAL_ID_CHECK` |

### Boarding (`com.campusbus.boarding`)
| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/driver/trips/today` | `DRIVER` | Trips assigned to logged-in driver for today |
| PATCH | `/api/driver/trips/{tripId}/state` | `DRIVER` | `{ status }` — validates strict state transition |
| GET | `/api/driver/trips/{tripId}/qr-token` | `DRIVER` | Returns `{ payload, expiresInSeconds }` during `BOARDING` |
| GET | `/api/driver/trips/{tripId}/boarding-feed` | `DRIVER` | Returns `{ boardedCount, busCapacity, recentBoardings }` |
| GET | `/api/driver/trips/{tripId}/lookup` | `DRIVER` | `?regNo=...` → `{ studentId, loginId, fullName, eligible, reason }` |
| POST | `/api/driver/trips/{tripId}/manual-board` | `DRIVER` | `{ studentId, overrideReason }` |
| POST | `/api/student/board/scan` | `STUDENT` | `{ qrPayload }` → logs `QR_SCAN` boarding |

### Tracking & Student Home (`com.campusbus.tracking` / `admin`)
| Method | Path | Access | Notes |
|---|---|---|---|
| GET | `/api/student/home` | `STUDENT` | Active notices, assigned route/stops, today's trip summary |
| POST | `/api/driver/trips/{tripId}/ping` | `DRIVER` | `{ lat, lng, accuracy }` (sent every 10–15s; also used by Demo Simulator) |
| POST | `/api/driver/trips/{tripId}/stops/{stopId}/reach` | `DRIVER` | 1-Tap manual stop fallback (`MANUAL_DRIVER`) |
| POST | `/api/driver/trips/{tripId}/incident` | `DRIVER` | `{ incidentFlag, incidentNote }` |
| GET | `/api/trips/{tripId}/live-status` | Auth | Polled every 10s: stops timeline, ETAs, last ping, `signalStatus`, incident |

---

## 7. Frontend UI & Git Conventions

- **Design:** Clean mobile-first responsive layout using Tailwind CSS. Driver `BOARDING` and `IN_TRANSIT` views must use large, high-contrast buttons and never mix QR scanning with transit stop controls on the same screen.
- **Polling:** Poll `/api/trips/{tripId}/live-status` every 10 seconds on the Live Status page and `/api/driver/trips/{tripId}/boarding-feed` every 3–5 seconds in Boarding Mode.
- **HTTPS Requirement:** Test mobile QR camera and GPS over HTTPS (ngrok / Cloudflare Tunnel / Vercel preview), not plain local HTTP.
- **Git Rules:** Branch naming `feat/<module>-<short-task>` or `fix/<issue>`. Pull `origin main` daily. Every PR requires 1 teammate approval and passing `mvn test`.