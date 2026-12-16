package com.medsutra.medical;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface MedicalRecordRepository extends JpaRepository<MedicalRecord, Integer> {List<MedicalRecord> findByHospitalIdAndPatientIdOrderByVisitDateDesc(Integer hospitalId,Integer patientId);
}
