package com.medsutra.nursing;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface NursingObservationRepository extends JpaRepository<NursingObservation,Integer>{List<NursingObservation> findByHospitalIdAndAdmissionIdOrderByRecordedAtDesc(Integer hospitalId,Integer admissionId);}
