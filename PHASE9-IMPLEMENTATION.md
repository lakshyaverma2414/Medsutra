# Phase 9 — Pharmacy & Prescription Integration

## Goal
Connect clinical prescriptions to actual pharmacy inventory and dispensing.

## Changes
- Added `PrescriptionMedicine` entity with prescribed quantity, dispensed quantity, dosage, frequency and duration.
- Clinical consultation now converts structured `medicinesJson` entries into prescription medicine rows.
- Medicine entries may identify inventory using `medicineId`; legacy `name` is also accepted and resolved within the hospital.
- Pharmacy dispensing now requires every medicine to exist on the prescription.
- Dispensing cannot exceed the prescribed quantity.
- Dispensing tracks cumulative quantity already dispensed, allowing partial fills.
- Expired medicines cannot be dispensed.
- Hospital ownership is validated for prescriptions and medicines.
- Stock deduction and prescription dispensing state update are transactional.
- Medicine billing continues to be generated from actual dispensed quantity.
- Added `GET /prescriptions/{prescriptionId}/items` for prescription item visibility.

## Structured prescription format
```json
[
  {
    "medicineId": 1,
    "quantity": 10,
    "dose": "500mg",
    "frequency": "1-0-1",
    "days": 5
  }
]
```

## Workflow
Consultation → Prescription → Prescription Medicine Items → Pharmacy Validation → Stock Deduction → Partial/Complete Dispensing → Medicine Billing.

## Validation
Static Java structure and source checks performed. Full Maven/PostgreSQL runtime verification is pending because those runtime dependencies are not available in the current execution environment.
