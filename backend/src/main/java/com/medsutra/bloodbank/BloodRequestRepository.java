package com.medsutra.bloodbank;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface BloodRequestRepository extends JpaRepository<BloodRequest,Integer> {
 List<BloodRequest> findByHospitalIdOrderByRequestedAtDesc(Integer hospitalId);
 List<BloodRequest> findByHospitalIdAndPatientIdOrderByRequestedAtDesc(Integer hospitalId,Integer patientId);
}
