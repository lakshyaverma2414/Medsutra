package com.medsutra.patient;

import com.medsutra.common.AuthUtil;
import com.medsutra.ward.Admission;
import com.medsutra.ward.AdmissionRepository;
import com.medsutra.ward.DischargeDocument;
import com.medsutra.ward.DischargeDocumentRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/patient-portal/discharge-documents")
@PreAuthorize("hasRole('PATIENT')")
public class PatientDischargeController {
    private final AuthUtil auth;
    private final PatientRepository patients;
    private final AdmissionRepository admissions;
    private final DischargeDocumentRepository documents;

    public PatientDischargeController(AuthUtil auth, PatientRepository patients, AdmissionRepository admissions, DischargeDocumentRepository documents) {
        this.auth=auth; this.patients=patients; this.admissions=admissions; this.documents=documents;
    }

    @GetMapping
    public List<DischargeDocument> documents(Authentication authentication) {
        Patient patient = patient(authentication);
        return documents.findByHospitalIdAndPatientIdOrderByGeneratedAtDesc(auth.hospitalId(authentication), patient.getId());
    }

    @GetMapping("/{id}")
    public DischargeDocument document(Authentication authentication,@PathVariable Integer id) {
        Patient patient = patient(authentication);
        DischargeDocument document = documents.findById(id).orElseThrow(() -> new IllegalArgumentException("Discharge document not found"));
        if(!patient.getId().equals(document.getPatientId()) || !patient.getHospitalId().equals(document.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return document;
    }

    private Patient patient(Authentication authentication) {
        Patient patient=patients.findById(auth.patientId(authentication)).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        if(!auth.hospitalId(authentication).equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return patient;
    }
}
