# Phase 8 — Longitudinal Patient EHR

## Goal
Unify patient demographics and the major hospital workflows into a single hospital-scoped patient profile.

## Patient profile
`GET /patients/{patientId}/profile`

Returns:
- demographics and safety information
- appointments
- medical records
- prescriptions
- laboratory orders and reports
- admissions
- inpatient notes
- bills

## Profile update
`PATCH /patients/{patientId}/profile`

Updates patient demographics, allergies, emergency contact, medical history, condition and contact details while preserving hospital ownership.

## Security
Both profile retrieval and updates verify that the patient belongs to the authenticated hospital.

## UI
The HMS Patient Registry now provides **View Profile** and displays a longitudinal patient summary without leaving the hospital workspace.
