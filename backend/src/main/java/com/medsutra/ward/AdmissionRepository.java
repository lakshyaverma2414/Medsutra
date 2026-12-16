package com.medsutra.ward;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface AdmissionRepository extends JpaRepository<Admission,Integer> {
 List<Admission> findByHospitalIdOrderByAdmittedAtDesc(Integer hospitalId);
 boolean existsByHospitalIdAndPatientIdAndStatus(Integer hospitalId,Integer patientId,String status);
 Optional<Admission> findFirstByHospitalIdAndEmergencyIdOrderByAdmittedAtDesc(Integer hospitalId,Integer emergencyId); List<Admission> findByHospitalIdAndPatientIdOrderByAdmittedAtDesc(Integer hospitalId,Integer patientId);
}
