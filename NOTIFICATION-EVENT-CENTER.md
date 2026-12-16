# Phase 14 — Notifications & Hospital Event Center

MedSutra now provides a role-targeted notification center for operational events.

## Event flow
- Appointment created → Doctor + Receptionist
- Emergency accepted → Nurse + Emergency Coordinator
- Emergency admission → Nurse + Doctor
- Lab result finalized → Doctor
- Medicine dispensed → Billing Staff
- Low medicine stock → Pharmacist
- Payment received → Billing Staff

## APIs
- `GET /notifications`
- `GET /notifications/unread-count`
- `PATCH /notifications/{id}/read`

`HOSPITAL_ADMIN` can view all hospital notifications. Staff receive notifications targeted to their role.
