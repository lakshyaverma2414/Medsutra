# Phase 13 — Hospital Staff & RBAC

## Purpose
Introduce hospital staff accounts and role-based access control while preserving the existing hospital administrator login.

## Staff roles
- DOCTOR — consultation, clinical records, prescriptions, selected lab/emergency access
- NURSE — patient/ward/admission and emergency operations
- RECEPTIONIST — patient registration and appointment/front-desk workflows
- LAB_TECHNICIAN — laboratory workflow
- PHARMACIST — pharmacy and dispensing workflow
- BILLING_STAFF — billing and payment workflow
- EMERGENCY_COORDINATOR — emergency, ambulance and transfer coordination
- HOSPITAL_ADMIN — full hospital access and staff administration

## Authentication
`POST /auth/staff/login` authenticates a staff member and returns a JWT containing the hospital and staff role. Existing hospital-admin login remains supported.

## Staff administration
- `GET /staff`
- `POST /staff`
- `PATCH /staff/{id}`
- `GET /staff/roles`

Staff creation/update is restricted to HOSPITAL_ADMIN and is hospital-scoped.

## Protected domains
Method-level Spring Security checks protect patient, appointment, clinical, lab, pharmacy, billing, emergency, ward, ambulance, transfer, resource and doctor APIs according to role.

## Audit
Staff creation and updates are recorded in the existing audit log with hospital scope, action, entity and details.

## Demo accounts
When `SEED_DEMO_DATA=true`, operational staff are seeded for the first demo hospital with password `pass123`:
- doctor.staff@medsutra.local
- nurse@medsutra.local
- reception@medsutra.local
- lab@medsutra.local
- pharmacy@medsutra.local
- billing@medsutra.local
- emergency@medsutra.local

Change demo passwords before any non-development deployment.
