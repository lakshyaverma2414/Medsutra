package com.medsutra.patient;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/patient-portal/clinical-timeline")
@PreAuthorize("hasRole('PATIENT')")
public class PatientClinicalTimelineController {
    private final ClinicalTimelineService timeline;
    private final AuthUtil auth;
    private final PatientRepository patients;

    public PatientClinicalTimelineController(ClinicalTimelineService timeline, AuthUtil auth, PatientRepository patients) {
        this.timeline = timeline;
        this.auth = auth;
        this.patients = patients;
    }

    @GetMapping
    public List<ClinicalTimelineService.TimelineEvent> get(Authentication authentication) {
        Integer patientId = auth.patientId(authentication);
        Patient patient = patients.findById(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        if (!auth.hospitalId(authentication).equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return timeline.build(patient.getHospitalId(), patientId);
    }
}
