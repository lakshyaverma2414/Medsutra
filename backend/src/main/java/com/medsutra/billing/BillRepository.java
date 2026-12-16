package com.medsutra.billing;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BillRepository extends JpaRepository<Bill, Integer> {List<Bill> findByHospitalIdOrderByCreatedAtDesc(Integer hospitalId);
    List<Bill> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(Integer hospitalId, Integer patientId);
    java.util.Optional<Bill> findFirstByHospitalIdAndPatientIdAndAppointmentIdOrderByCreatedAtDesc(Integer hospitalId, Integer patientId, Integer appointmentId);
    java.util.Optional<Bill> findFirstByHospitalIdAndPatientIdAndAdmissionIdOrderByCreatedAtDesc(Integer hospitalId,Integer patientId,Integer admissionId);
}
