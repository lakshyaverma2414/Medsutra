# MedSutra Phase 3 — HMS workflow hardening

## Completed
- Added doctor working schedules with weekday/time windows.
- Appointment creation now validates hospital ownership of doctor and patient.
- Appointment creation rejects past dates, unscheduled times and occupied slots.
- Added appointment lookup by doctor.
- Added schedule create/update/list APIs.
- Admission now validates patient and bed ownership, bed availability and duplicate active admissions.
- Admission marks the selected bed as OCCUPIED atomically.
- Discharge releases the occupied bed atomically.
- Demo seed data now creates doctor schedules, wards, beds and patients.
- HMS frontend now displays doctor schedules and ward/bed availability.

## APIs added/updated
- GET /appointments/doctor/{doctorId}
- GET /appointments/schedules
- POST /appointments/schedules
- PATCH /appointments/schedules/{id}
- POST /appointments (validated scheduling workflow)
- POST /wards/admissions (validated admission + bed allocation)
- PATCH /wards/admissions/{id}/discharge (validated discharge + bed release)

## Local validation
This environment has Java 21 and Node.js installed, but Maven, Docker and external package repositories are unavailable. Therefore dependency-backed compilation and a live PostgreSQL integration run could not be executed here. Static source checks and project-structure validation were performed.

## Next runtime sequence
1. Start PostgreSQL.
2. Start Spring Boot with `SEED_DEMO_DATA=true`.
3. Start FastAPI/Ollama.
4. Start React/Vite.
5. Run the smoke-test scripts in `backend/scripts/`.
6. Verify appointment -> consultation -> records -> lab -> billing workflows against PostgreSQL.
