# Phase 15 — Hospital Reporting & Analytics

MedSutra now provides hospital-admin reporting across patients, appointments, emergencies, admissions, laboratory, beds, pharmacy inventory and billing.

## APIs
- `GET /reports/dashboard` — existing operational dashboard.
- `GET /reports/analytics?from=YYYY-MM-DD&to=YYYY-MM-DD` — role-protected analytics report.
- `GET /reports/analytics/export?from=YYYY-MM-DD&to=YYYY-MM-DD` — CSV daily operations export.

Analytics is hospital-scoped and restricted to `HOSPITAL_ADMIN`.

## Report groups
- Operational summary: patients, doctors, appointments, emergencies and admissions.
- Clinical operations: lab orders and completion counts.
- Capacity: occupied/available beds and occupancy percentage.
- Pharmacy: low-stock and expired medicine counts plus inventory watchlist.
- Finance: invoiced, paid and outstanding balances.
- Daily trend: appointments, emergencies, admissions, lab orders, invoiced and paid amounts.
- Status distributions for appointments and emergencies.
