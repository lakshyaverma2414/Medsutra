# Phase 25 — Medical Records & Clinical Document Management

## Goal
Provide a unified chronological clinical timeline across the MedSutra patient record while keeping existing domain records as the system of record.

## Backend
Added `ClinicalTimelineService`, which aggregates hospital-scoped patient activity from:
- appointments
- medical records / consultations
- prescriptions
- laboratory orders
- laboratory reports
- admissions and discharge events
- inpatient notes
- nursing observations
- medication administrations
- nursing care tasks
- discharge documents
- billing events

Timeline events are normalized to a common shape:
- `type`
- `timestamp`
- `title`
- `summary`
- `sourceId`
- `status`
- `doctorId`
- `admissionId`

Events are sorted newest-first. Long text is normalized and capped for safe timeline rendering.

## APIs
Hospital/clinical staff:

`GET /patients/{patientId}/clinical-timeline`

Allowed hospital roles are the same roles used for patient clinical access. Hospital ownership is enforced. A PATIENT token can only request its own patient ID.

Patient portal:

`GET /patient-portal/clinical-timeline`

The patient ID is taken from the authenticated JWT and the hospital ownership is verified before the timeline is built.

## Frontend
Added:
- `/patient/timeline` patient-facing clinical timeline page
- Patient Portal link to Clinical Timeline
- Hospital Management patient profile now includes a unified timeline panel

The patient timeline presents clinical events in reverse chronological order with event type, status, admission reference and timestamp.

## Design notes
This phase intentionally does not replace the existing entities with one polymorphic database table. The domain entities remain authoritative; the timeline is a read/aggregation layer. This keeps clinical, billing, laboratory and nursing workflows independently maintainable.

No clinical decision-making is performed by the timeline. It is a presentation and longitudinal-record aggregation feature.
