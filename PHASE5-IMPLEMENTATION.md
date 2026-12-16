# MedSutra Phase 5 — Laboratory, Pharmacy and Billing Workflow

## Clinical-to-billing flow

Appointment completion creates the consultation record and an automatic consultation charge. Optional lab orders remain `ORDERED` until a technician finalizes the result.

Finalizing a lab report:
- validates hospital ownership
- requires a result summary
- creates/updates the final report
- marks the lab order `COMPLETED`
- adds the lab price to the patient's appointment bill

Pharmacy dispensing:
- validates prescription ownership
- validates each medicine belongs to the hospital
- checks available stock
- deducts stock transactionally
- calculates the medicine charge from `unitPrice × quantity`
- adds the amount to the appointment bill

## APIs

### Laboratory
`POST /lab/orders/{id}/report`

```json
{"resultSummary":"CBC within reference range","reportText":"Detailed report..."}
```

### Pharmacy
`POST /pharmacy/prescriptions/{prescriptionId}/dispense`

```json
[
  {"medicineId":1,"quantity":10},
  {"medicineId":2,"quantity":5}
]
```

### Billing
`GET /billing`
`GET /billing/patient/{patientId}`
`PATCH /billing/{id}/payment`

Payment status is restricted to `PENDING`, `PARTIALLY_PAID`, `PAID`, or `REFUNDED`.

## Billing composition

A bill is grouped by hospital + patient + appointment and can accumulate:
- consultation amount
- lab amount
- medicine amount
- room amount
- other amount
- discount

The total is recalculated after every charge.

## Safety

All new workflows are hospital-scoped. Pharmacy stock deduction and billing updates are transactional. Cross-hospital medicine, prescription, lab order and bill access is rejected.
