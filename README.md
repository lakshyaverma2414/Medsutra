# MedSutra

MedSutra is a full-stack Hospital Management System (HMS), Regional Blood Network, and AI-assisted Emergency Coordination platform. It connects public SOS/patient portals, hospital clinical and administrative operations, cross-hospital resource/blood/patient transfers, and an independent FastAPI + Ollama AI triage and grounded medical/operations chat service.

## Tech Stack

- **Frontend:** React 19, React Router 7, Vite 8, Tailwind CSS 4, Leaflet, Lucide React, Motion
- **Backend:** Java 21, Spring Boot 3.5.6 (Web, Security + JWT `jjwt 0.12.7`, Validation, Spring Data JPA / Hibernate, Actuator)
- **Database:** PostgreSQL 14+ (Docker uses `postgres:17-alpine`)
- **AI Service:** Python 3.11+, FastAPI, Uvicorn, Pydantic, `psycopg2-binary`, Ollama (`llama3.2`)

## Architecture

```text
React 19 + Vite (:5173)
        |
        | REST / JWT
        v
Spring Boot 3.5.6 (:3000)
  |-- Auth & RBAC (Hospital Admin, Staff Roles, Patient Portal)
  |-- HMS Core (Patients, Doctors, Appointments/OPD, Reception, Clinical,
  |             Prescriptions, Lab, Pharmacy, Wards/Beds/Inpatient, Billing, Audit)
  |-- Regional Coordination (User Emergencies, Ambulances, Patient Transfers,
  |                          Blood Bank, Blood Stock & Network Transfers)
  |-- AI & Routing Proxies (/ai/*, /route-proxy)
        |
        +----> PostgreSQL (:5432)
        |
        +----> FastAPI AI Service (:8000) ----> Ollama (:11434, llama3.2)
```

## Project Structure

- `frontend/` — Main React + Vite web application (`src/App.jsx` routing across Public, Patient, Hospital, HMS, Blood Bank, and Control Room views)
- `backend/` — Java 21 + Spring Boot REST API (`com.medsutra`)
- `ai/` — FastAPI AI triage and grounded chat microservice (`app/main.py`, `triage_engine.py`, `hospital_selector.py`, `ai_context_loader.py`, `ollama_client.py`, `chat_memory.py`)
- `other-modules/` — Supplementary public/user UI modules
- `backend-legacy/` — Legacy Node.js + Express + Prisma backend preserved as migration reference
- `docker-compose.yml` — Multi-container stack (`postgres`, `backend`, `ai`, `ollama`, `frontend`)
- `.env.example` — Environment variable template (never commit real `.env` secrets)

## Key Features

### 1. Public Emergency, Triage & Ambulance Tracking
- **SOS & AI Triage (`/emergency/form`):** Submits patient age, symptoms, vitals, and location through Spring Boot (`/user/emergency`) to the AI triage service to assess urgency and recommend/rank nearby hospitals.
- **Live Ambulance Tracking (`/emergency/tracking/:requestId`):** Tracks dispatch status, assigned hospital/ambulance updates, and routing details.
- **Emergency Hospitals Directory (`/user/emergency-hospitals`):** Public view of participating hospitals, bed availability, emergency capabilities, and contacts via `GET /user/hospitals`.
- **Blood Donation & Ambulance Services (`/blood-donation`, `/user/donate-blood`, `/user/ambulance-services`):** Public discovery for donor pledges and ambulance coordination.

### 2. AI Triage & Grounded Medical/Operations Chat
- **Clinical & Hospital Chat (`/user/medical-chat` & embedded assistant):** Powered by `ai` (`llama3.2` via Ollama) with database context loading for real-time hospital capacities, specializations, and blood availability alongside symptom guidance.
- **Proxy Integration:** Spring Boot (`AiController`) forwards `/ai/triage` and `/ai/chat` calls to `AI_SERVICE_URL`.

### 3. Hospital Management System (HMS)
- **HMS Workspace (`/hospital/management`, `/hospital/operations`, `/hospital/doctors`):**
  - Reception patient registration & walk-in intake
  - Doctor profiles, weekly availability windows, and slot-based appointment scheduling/rescheduling (`AppointmentController`, `AppointmentService`)
  - Clinical consultations, medical records, and prescriptions
  - Laboratory order queue and result reporting
  - Pharmacy inventory and dispensing
  - Inpatient wards, bed allocation, admission/discharge workflows, billing, staff RBAC management, and audit logs (`/audit`)

### 4. Blood Bank & Cross-Hospital Network
- **Local Inventory & Bank Operations (`/hospital/blood-bank`):** Reconciled tracking between hospital blood stock (`blood-stock`) and blood bank entries (`blood-bank`).
- **Network Blood & Patient Transfers (`/hospital/blood-transfers`, `/hospital/patient-transfers`):**
  - Aggregated cross-hospital blood availability (`GET /blood-stock/network`)
  - Directed blood transfer lifecycle (`POST /blood-transfers` -> `accept` -> `complete`) and inter-hospital emergency/patient transfers (`/hospital/emergencies`, `/hospital/user-emergencies`)

### 5. Patient Self-Service Portal
- **Patient Login & Portal (`/patient/login`, `/patient/portal`):** Secure patient access to live doctor slot availability (`/patient/appointments`), billing summaries (`/patient/billing`), and visit/clinical timeline (`/patient/timeline`).

## Local Development

### Option A: Docker Compose

```powershell
docker compose up --build
```

Services expose `frontend` (`:5173`), `backend` (`:3000`), `ai` (`:8000`), `postgres` (`:5432`), and `ollama` (`:11434`). Pull the model inside the Ollama container if not yet cached:

```powershell
docker compose exec ollama ollama pull llama3.2
```

### Option B: Run Services Locally

#### Prerequisites
- Java 21 & Maven 3.9+
- Node.js 20+
- Python 3.11+
- PostgreSQL 14+
- Ollama (with `llama3.2` pulled for full AI responses)

#### 1. Configure Environment
Copy `.env.example` into your local environment or service config without committing `.env` files:

```env
# Frontend (frontend/.env)
VITE_API_BASE_URL=http://localhost:3000

# Backend (backend env)
DATABASE_URL=jdbc:postgresql://localhost:5432/medsutra
DB_USER=<your-db-user>
DB_PASSWORD=<your-db-password>
JWT_SECRET=<replace-with-long-random-secret>
JWT_EXPIRATION_MS=604800000
CORS_ALLOWED_ORIGINS=http://localhost:5173
JPA_DDL_AUTO=update
SEED_DEMO_DATA=true
AI_EMERGENCY_API_URL=http://localhost:8000/triage
AI_SERVICE_URL=http://localhost:8000
```

Create the PostgreSQL database (`medsutra` or matching `DATABASE_URL`).

#### 2. Start Ollama & FastAPI AI Service
```powershell
ollama pull llama3.2

cd ai
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

#### 3. Start Spring Boot Backend
```powershell
cd backend
mvn spring-boot:run
```
Backend API runs at `http://localhost:3000` (health check: `GET /actuator/health`).

#### 4. Start Frontend
```powershell
cd frontend
npm install
npm run dev
```
Frontend runs at `http://localhost:5173`.

## Demo Seeded Accounts (Local Dev Only)

When `SEED_DEMO_DATA=true` on an empty database, `DataInitializer` seeds demo hospitals, doctors, blood stock, staff accounts, and patients with password `pass123`:

- **Hospitals (`POST /auth/login`):** `myhospital@mp.gov.in`, `pcsethihospital@mp.gov.in`
- **Staff (`POST /auth/staff/login`):** `doctor.staff@medsutra.local` (`DOCTOR`), `nurse@medsutra.local` (`NURSE`), `reception@medsutra.local` (`RECEPTIONIST`), `lab@medsutra.local` (`LAB_TECHNICIAN`), `pharmacy@medsutra.local` (`PHARMACIST`), `billing@medsutra.local` (`BILLING_STAFF`), `emergency@medsutra.local` (`EMERGENCY_COORDINATOR`), `bloodbank@medsutra.local` (`BLOOD_BANK_STAFF`)
- **Patients (`POST /auth/patient/login`):** `patient11@medsutra.local`, `patient12@medsutra.local`, `patient13@medsutra.local`

## Verification & Build Checks

- **Backend compile:**
  ```powershell
  cd backend
  mvn -q test-compile
  ```
- **Frontend production build:**
  ```powershell
  cd frontend
  npm run build
  ```
- **AI service syntax check:**
  ```powershell
  cd ai
  .\.venv\Scripts\python.exe -m py_compile app\main.py app\triage_engine.py app\ai_module_service.py app\hospital_selector.py app\ai_context_loader.py app\ollama_client.py app\chat_memory.py
  ```

## Deployment & Security Notes

- Never commit `.env` files, database credentials, or third-party API keys. Keep `.gitignore` excluding `.env`, `.env.*` (except `.env.example` / `.env.sample`), `backend/target/`, `node_modules/`, `.venv/`, and `*.log`.
- In production, set `JWT_SECRET` to a cryptographically strong secret, restrict `CORS_ALLOWED_ORIGINS` to your frontend origin, set `JPA_DDL_AUTO=validate`, and set `SEED_DEMO_DATA=false`.
