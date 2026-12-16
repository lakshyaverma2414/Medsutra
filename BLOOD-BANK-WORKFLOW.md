# MedSutra Phase 17 — Blood Bank Workflow

## Workflow

Blood inventory is managed as expiry-aware batches. Each batch tracks total, reserved and issued units. Aggregate `/blood-stock` availability is synchronized from non-expired, unreserved inventory.

A patient blood request validates hospital ownership and requested ABO/Rh group. Reservation uses an explicit compatibility matrix and FIFO expiry ordering. A compatible donor group may be allocated when the exact group is unavailable; the response records that final crossmatch is required before transfusion.

Request lifecycle:

`REQUESTED -> RESERVED -> ISSUED`

Cancellation releases reservations. Rejected requests do not consume inventory. Issuance consumes reserved units transactionally, updates stock, adds a blood-bank service charge, and creates a nurse notification.

## APIs

- `GET /blood-bank/inventory`
- `POST /blood-bank/inventory`
- `GET /blood-bank/requests`
- `GET /blood-bank/patients/{patientId}/requests`
- `POST /blood-bank/requests`
- `POST /blood-bank/requests/{id}/reserve`
- `POST /blood-bank/requests/{id}/issue`
- `POST /blood-bank/requests/{id}/reject`
- `POST /blood-bank/requests/{id}/cancel`

Inter-hospital blood transfers now enforce source/destination ownership and consume source inventory on completion while creating a destination inventory batch.

## Safety note

Compatibility is implemented as an application-level prototype rule. Clinical transfusion still requires qualified staff, blood typing/crossmatching, screening, and applicable institutional protocols before administration.
