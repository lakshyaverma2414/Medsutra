# Phase 23 — Patient Payments & Billing Portal

## Workflow

Patient Portal → My Bills → Invoice Details → Outstanding Balance → Payment → Receipt → Updated Invoice.

## Backend

- `GET /patient-portal/billing`
- `GET /patient-portal/billing/{billId}`
- `POST /patient-portal/billing/{billId}/payments`
- `GET /patient-portal/billing/{billId}/receipt/{paymentId}`

All endpoints require `PATIENT` authentication. A bill is accessible only when its patient ID matches the authenticated patient and its hospital matches the authenticated patient's hospital.

## Payments

Patient-facing payment methods are `UPI`, `CARD`, `NET_BANKING`, and `ONLINE`. Payment amount cannot exceed the outstanding balance. Each recorded payment receives a receipt number and updates the invoice paid amount, balance and status through the existing transactional billing service.

This phase records a payment inside the prototype; it does not integrate a third-party payment gateway or process real card/UPI credentials.

## Frontend

Added `/patient/billing` with invoice list, invoice line items, component totals, payment history, outstanding balance and payment form. Patient Portal navigation links to appointments and billing.
