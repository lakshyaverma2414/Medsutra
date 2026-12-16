# Phase 18 — Doctor Clinical Workspace

## Workflow

Doctor Login → My Schedule → Today's Appointments → Patient Clinical Profile → Consultation → Medical Record + Prescription + Lab Order → Complete Consultation → EHR + Billing.

## Backend

- `GET /doctor-workspace?date=YYYY-MM-DD` resolves the authenticated doctor's profile from the JWT email and returns the selected day's appointments.
- `GET /doctor-workspace/patients/{patientId}` returns a hospital-scoped patient snapshot.
- Doctor staff accounts are linked to a Doctor profile through the doctor's email. The seeded operational doctor account is `doctor.staff@medsutra.local`.
- Doctor users can only complete consultations assigned to their own Doctor profile. Hospital administrators retain administrative clinical access.

## Frontend

Doctor users receive a `Doctor Workspace` tab with date selection, assigned appointments, patient snapshot, and a direct action to start a consultation using the existing clinical workflow.

## Security

Hospital ownership is checked for doctor, appointment and patient records. Clinical completion is additionally restricted to the assigned doctor for `DOCTOR` role users.
