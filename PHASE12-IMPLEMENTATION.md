# Phase 12 — Billing & Invoice Management

## Goal
Upgrade MedSutra billing from aggregate category amounts to a structured hospital invoice workflow.

## Implemented
- Invoice numbers and due dates.
- Bill line items with category, description, quantity, unit price and amount.
- Consultation, laboratory, pharmacy and inpatient room charges create line items.
- Subtotal, discount, tax, total, paid amount and balance due.
- Payment records with method, reference, timestamp and notes.
- Partial and full payment handling with automatic payment status.
- Hospital ownership validation for invoice, item and payment operations.
- Invoice detail endpoint returning bill, line items and payments.
- Patient billing history remains available.
- Hospital Management UI now includes a Billing tab with invoice register, line items, payment history and payment capture.

## APIs
- `GET /billing`
- `GET /billing/{id}`
- `GET /billing/{id}/items`
- `GET /billing/{id}/payments`
- `POST /billing`
- `PATCH /billing/{id}`
- `POST /billing/{id}/payments`
- `GET /billing/patient/{patientId}`

## Billing lifecycle

```text
Consultation / Lab / Pharmacy / Room
                ↓
          Bill Line Items
                ↓
             Subtotal
                ↓
        Discount + Tax
                ↓
              Total
                ↓
             Payments
                ↓
      Paid / Partially Paid / Pending
```

## Validation
- Java source brace validation passed.
- Full Maven compilation was not available because Maven/dependencies are not installed in the execution environment.
- Full frontend build was not available because `node_modules` is not present.
