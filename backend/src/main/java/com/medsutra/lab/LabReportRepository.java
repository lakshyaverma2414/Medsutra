package com.medsutra.lab;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface LabReportRepository extends JpaRepository<LabReport, Integer> {List<LabReport> findByHospitalIdAndPatientIdOrderByReportedAtDesc(Integer hospitalId,Integer patientId);
    java.util.Optional<LabReport> findByLabOrderId(Integer labOrderId);
}
