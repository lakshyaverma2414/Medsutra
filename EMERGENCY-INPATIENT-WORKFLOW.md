# Phase 7 — Emergency to Inpatient Workflow

## Goal
Connect an accepted hospital-to-hospital emergency request to the inpatient workflow.

## Flow

```text
Emergency Request
      ↓
Hospital Accepts
      ↓
Accepted Emergency
      ↓
Admit Patient + Select Bed
      ↓
Admission (type = EMERGENCY)
      ↓
Bed = OCCUPIED
      ↓
Emergency stores patientId + admissionId
      ↓
Inpatient Notes / Treatment
      ↓
Discharge
      ↓
Bed = AVAILABLE
      ↓
Room Charge → Bill
```

## Backend

`FeatureEmergency` now carries `patientId` and `admissionId` after admission.

`Admission` now carries `emergencyId`, preserving the source emergency context.

New endpoint:

`POST /emergencies/{id}/admit`

Payload:

```json
{
  "patientId": 1,
  "bedId": 5,
  "diagnosis": "Acute respiratory distress",
  "initialTreatmentSummary": "Oxygen support and monitoring started"
}
```

The endpoint requires the emergency to be accepted by the authenticated hospital. It validates the patient and bed through the existing transactional ward admission workflow.

## Frontend

Accepted emergency requests now expose **Admit Patient**. The hospital can provide patient ID and an available bed ID, then start the inpatient workflow without manually creating a separate admission.

## Billing

Admission itself does not create a duplicate bill. Existing inpatient discharge logic calculates room charges from the ward daily rate and attaches the charge to the admission bill.

## Safety rules

- Only the hospital that accepted the emergency can admit it.
- Only an `ACCEPTED` emergency can be admitted.
- The same emergency cannot create multiple admissions.
- Patient must belong to the hospital.
- Bed must belong to the hospital and be `AVAILABLE`.
- Existing active-admission validation remains enforced.
- Admission and bed assignment are transactional.
