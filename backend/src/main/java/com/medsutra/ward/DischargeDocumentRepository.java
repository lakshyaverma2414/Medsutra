package com.medsutra.ward;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface DischargeDocumentRepository extends JpaRepository<DischargeDocument,Integer> {
    Optional<DischargeDocument> findFirstByHospitalIdAndAdmissionIdOrderByGeneratedAtDesc(Integer hospitalId,Integer admissionId);
    List<DischargeDocument> findByHospitalIdAndPatientIdOrderByGeneratedAtDesc(Integer hospitalId,Integer patientId);
}
