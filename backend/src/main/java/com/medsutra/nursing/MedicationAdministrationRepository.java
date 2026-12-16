package com.medsutra.nursing;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface MedicationAdministrationRepository extends JpaRepository<MedicationAdministration,Integer>{List<MedicationAdministration> findByHospitalIdAndAdmissionIdOrderByAdministeredAtDesc(Integer hospitalId,Integer admissionId);}
