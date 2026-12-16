package com.medsutra.medical;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/prescriptions")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','PHARMACIST','NURSE')")
public class PrescriptionController {
    final PrescriptionRepository r;
    final PrescriptionMedicineRepository items;
    final AuthUtil a;

    PrescriptionController(PrescriptionRepository r, PrescriptionMedicineRepository items, AuthUtil a) {
        this.r = r;
        this.items = items;
        this.a = a;
    }

    @GetMapping
    public List<Prescription> hospitalAll(Authentication x) {
        return r.findByHospitalIdOrderByCreatedAtDesc(a.hospitalId(x));
    }

    @GetMapping("/patient/{patientId}")
    public List<Prescription> all(Authentication x, @PathVariable Integer patientId) {
        return r.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(a.hospitalId(x), patientId);
    }

    @GetMapping("/{prescriptionId}/items")
    public List<PrescriptionMedicine> items(Authentication x, @PathVariable Integer prescriptionId) {
        Prescription p = r.findById(prescriptionId).orElseThrow();
        if (!a.hospitalId(x).equals(p.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return items.findByPrescriptionIdOrderByIdAsc(prescriptionId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR')")
    public Prescription create(Authentication x, @RequestBody Prescription p) {
        p.setId(null);
        p.setHospitalId(a.hospitalId(x));
        return r.save(p);
    }
}
