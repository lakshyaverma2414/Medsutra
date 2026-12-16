# Phase 22 — Patient Appointment & Online Booking

## Workflow
Patient login → doctor discovery → date selection → available schedule slots → booking request → reception/doctor notification → check-in → consultation.

## APIs
- `GET /patient-appointments/doctors`
- `GET /patient-appointments/doctors/{doctorId}/slots?date=YYYY-MM-DD`
- `GET /patient-appointments`
- `POST /patient-appointments`
- `POST /patient-appointments/{id}/cancel`
- `POST /patient-appointments/{id}/reschedule`

## Rules
- Patient identity comes from JWT.
- Hospital ownership is enforced.
- Only active doctors are bookable.
- Past dates are rejected.
- Slots come from active doctor schedules.
- Already-booked non-cancelled slots are hidden/rejected.
- Closed appointments cannot be cancelled/rescheduled.
- Booking continues to use the existing transactional AppointmentService, preserving consultation fee and notification behavior.
