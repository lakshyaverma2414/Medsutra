# Phase 6 — Inpatient Workflow

MedSutra now supports an inpatient lifecycle on the Java Spring Boot backend:

1. Patient admission assigns an available hospital bed.
2. Active admissions can receive progress/treatment notes.
3. Discharge requires a discharge summary and records diagnosis, treatment summary, condition at discharge and follow-up instructions.
4. Bed is released transactionally during discharge.
5. Inpatient days are calculated with a minimum of one billable day.
6. Ward `dailyRate` is used to calculate room charges.
7. A bill is created/updated against the admission and the room charge is recorded.

## APIs

- `GET /wards/admissions`
- `POST /wards/admissions`
- `GET /inpatient/admissions/{id}/notes`
- `POST /inpatient/admissions/{id}/notes`
- `POST /inpatient/admissions/{id}/discharge`

Example discharge payload:

```json
{
  "dischargeSummary": "Patient improved and is fit for discharge.",
  "diagnosis": "Acute infection",
  "treatmentSummary": "IV antibiotics and supportive care.",
  "conditionAtDischarge": "STABLE",
  "followUpInstructions": "Review after 7 days."
}
```

Ward records now support `dailyRate`, used for room billing.
