package com.medsutra.patient;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface PatientRepository extends JpaRepository<Patient, Integer> {List<Patient> findByHospitalId(Integer hospitalId); java.util.Optional<Patient> findByIdAndHospitalId(Integer id,Integer hospitalId);
}
