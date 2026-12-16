# Phase 24 — Discharge & Patient Exit Workflow

## Workflow

Doctor / authorized clinical staff initiate discharge -> discharge readiness check -> final inpatient room charge -> admission closed -> bed released -> discharge document generated -> final financial status calculated -> document exposed in Patient Portal.

## Discharge readiness

`GET /inpatient/admissions/{id}/discharge-readiness` validates that the admission is active and checks for incomplete laboratory orders. Pending laboratory work blocks discharge; outstanding billing is reported as a warning rather than silently ignored.

## Discharge

`POST /inpatient/admissions/{id}/discharge` requires a discharge summary and records diagnosis, treatment summary, condition at discharge and follow-up instructions. It calculates inpatient room charges, releases the assigned bed, closes the admission, and creates a final discharge document.

## Discharge document

The generated document contains a unique document number, admission/patient reference, diagnosis, treatment summary, discharge summary, condition, follow-up instructions, generation time, and financial status/outstanding balance.

## Patient portal

Patients can retrieve their own discharge documents through:

- `GET /patient-portal/discharge-documents`
- `GET /patient-portal/discharge-documents/{id}`

Access is restricted to the authenticated patient's own hospital-scoped records.

## Financial behavior

The workflow does not duplicate existing consultation/lab/pharmacy charges. It adds the final room/bed charge to the admission bill and calculates the patient's aggregate outstanding balance across hospital bills. Outstanding balance is reported on the discharge document; payment is not forcibly required by the prototype unless hospital policy is added later.
