package com.medsutra.medical;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PrescriptionRepository extends JpaRepository<Prescription, Integer> {
    List<Prescription> findByHospitalIdOrderByCreatedAtDesc(Integer hospitalId);
    List<Prescription> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(Integer hospitalId, Integer patientId);
}
