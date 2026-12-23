# Smart Campus Bus Management System

Role-based campus transport web app for **Day Scholars**, **Drivers**, and **Admins**.

## Stack
- **Frontend:** React (Vite + Tailwind CSS v4) + Leaflet + `html5-qrcode`
- **Backend:** Java 25 + Spring Boot 4.2.1 (Maven) + Spring Security (JWT) + Spring Mail
- **Database:** Supabase (PostgreSQL)

## Modules & Folder Ownership
- `auth` — Login, Email OTP (`LOGIN`, `FORGOT_PASSWORD`, `CHANGE_PASSWORD`), JWT
- `admin` — Roster CSV/CRUD, buses, routes, stops, daily trips, notices
- `boarding` — Trip state machine, 30s HMAC rotating QR, manual ID check & audit
- `tracking` — Hybrid GPS auto-geofencing, 1-tap fallback, ETA, incident alerts

Each module lives in its own folder on both ends:
- **Backend:** `backend/src/main/java/com/campusbus/{auth,admin,boarding,tracking}` (`common/` is shared)
- **Frontend:** `frontend/src/features/{auth,admin,boarding,tracking}` (`src/api/client.js` is shared)

## Repository Structure

| Folder / File | Purpose |
|---|---|
| `backend/` | Spring Boot REST API (`http://localhost:8080`) |
| `frontend/` | React + Vite + Tailwind UI (`http://localhost:5173`) |
| `db/` | Shared PostgreSQL schema and seed scripts (already applied on Supabase) |
| `docs/` | Project documentation and diagrams |
| `PROJECT_CONTRACT.md` | Shared API routes, schemas, and team contract — read before coding |

---

## Prerequisites
- **Java 25** (JDK)
- **Node.js** (LTS) & **npm**
- **Git**

---

## First-Time Local Setup

### 1. Clone the Repo
```bash
git clone [https://github.com/Venkata-Yaswanth-Reddy/smart-campus-bus.git](https://github.com/Venkata-Yaswanth-Reddy/smart-campus-bus.git)
cd smart-campus-bus