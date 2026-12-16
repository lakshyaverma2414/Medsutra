package com.medsutra.lab;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface LabOrderRepository extends JpaRepository<LabOrder, Integer> {List<LabOrder> findByHospitalIdOrderByOrderedAtDesc(Integer hospitalId); List<LabOrder> findByHospitalIdAndPatientIdOrderByOrderedAtDesc(Integer hospitalId,Integer patientId);
}
