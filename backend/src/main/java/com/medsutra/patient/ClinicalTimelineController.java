package com.medsutra.patient;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/patients")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_TECHNICIAN','PHARMACIST','BILLING_STAFF','EMERGENCY_COORDINATOR','PATIENT')")
public class ClinicalTimelineController {
    private final PatientRepository patients;
    private final ClinicalTimelineService timeline;
    private final AuthUtil auth;

    public ClinicalTimelineController(PatientRepository patients, ClinicalTimelineService timeline, AuthUtil auth) {
        this.patients = patients;
        this.timeline = timeline;
        this.auth = auth;
    }

    @GetMapping("/{patientId}/clinical-timeline")
    public List<ClinicalTimelineService.TimelineEvent> get(Authentication authentication, @PathVariable Integer patientId) {
        Patient patient = patients.findById(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        Integer hospitalId = auth.hospitalId(authentication);
        if (!hospitalId.equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if (auth.isPatient(authentication) && !patientId.equals(auth.patientId(authentication))) throw new IllegalArgumentException("Not authorized");
        return timeline.build(hospitalId, patientId);
    }
}
