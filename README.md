# Smart Campus Bus Management System

Role-based campus transport web app for **Day Scholars**, **Drivers**, and **Admins**.

## Stack
- **Frontend:** React (Vite) + Leaflet + `html5-qrcode`
- **Backend:** Java 25 + Spring Boot (Maven) + Spring Security (JWT) + Spring Mail
- **Database:** Supabase (PostgreSQL)

## Modules
- `auth` — Login, Email OTP (`LOGIN`, `FORGOT_PASSWORD`, `CHANGE_PASSWORD`), JWT
- `admin` — Roster CSV/CRUD, buses, routes, stops, daily trips, notices
- `boarding` — Trip state machine, 30s HMAC rotating QR, manual ID check & audit
- `tracking` — Hybrid GPS auto-geofencing, 1-tap fallback, ETA, incident alerts