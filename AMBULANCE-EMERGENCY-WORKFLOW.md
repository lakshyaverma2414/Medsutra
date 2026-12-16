# Phase 16 — Ambulance & Emergency Resource Management

## Workflow
Emergency Request → Accepted → Ambulance Dispatch → En Route → Arrived → Patient Picked Up → Hospital Arrived → Available.

## Backend
- Dedicated Ambulance entity with hospital ownership, registration, type, driver, location and lifecycle timestamps.
- Ambulance lifecycle is validated server-side; invalid state transitions are rejected.
- Dispatch requires an available ambulance and an emergency accepted by the hospital.
- Dispatch is transactional: ambulance state and emergency ambulance assignment are persisted together.
- Hospital arrival updates the emergency to `PATIENT_ARRIVED` unless it is already admitted/resolved.
- Notifications are emitted for dispatch, status changes and hospital arrival.
- Ambulance data is hospital-scoped.
- Demo seeding creates two ambulances per demo hospital.

## APIs
- `GET /ambulances`
- `GET /ambulances/available`
- `POST /ambulances`
- `PATCH /ambulances/{id}`
- `POST /ambulances/{id}/dispatch` with `{ "emergencyId": 1 }`
- `PATCH /ambulances/{id}/status` with `{ "status": "EN_ROUTE" }`

## Status transitions
- AVAILABLE → DISPATCHED
- DISPATCHED → EN_ROUTE or AVAILABLE
- EN_ROUTE → ARRIVED
- ARRIVED → PATIENT_PICKED_UP
- PATIENT_PICKED_UP → HOSPITAL_ARRIVED
- HOSPITAL_ARRIVED → AVAILABLE

## Frontend
The Hospital Management workspace includes an Ambulances tab with fleet counts, ambulance registration, dispatch to accepted emergencies, current assignment and next lifecycle action.

## Validation
Java source brace validation passed. Full Maven/Node runtime builds require the local dependency toolchain and database environment.
