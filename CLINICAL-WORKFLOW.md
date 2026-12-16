# MedSutra Clinical Workflow - Phase 4

The hospital workflow now supports completing an appointment through one transactional endpoint:

`POST /clinical/appointments/{appointmentId}/complete`

The request can create:
- a medical record;
- an optional prescription;
- an optional lab order;
- and mark the appointment `COMPLETED`.

All records are scoped to the authenticated hospital and the appointment's patient/doctor. A failed validation rolls the transaction back.

## Example request

```json
{
  "diagnosis": "Acute viral fever",
  "symptoms": "Fever and fatigue",
  "vitals": "BP 120/80, SpO2 98%",
  "clinicalNotes": "Hydration advised; follow-up if symptoms worsen.",
  "medicinesJson": "[{\"name\":\"Paracetamol\",\"dose\":\"500mg\",\"frequency\":\"1-0-1\",\"days\":5}]",
  "instructions": "Take after food",
  "followUpDate": "2026-10-02",
  "labTestName": "CBC",
  "labPriority": "NORMAL",
  "labClinicalNote": "Rule out infection"
}
```

The React Hospital Management workspace now exposes a **Clinical** tab for this workflow.
