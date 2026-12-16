package com.medsutra.doctor;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface DoctorRepository extends JpaRepository<Doctor, Integer> {List<Doctor> findByHospitalId(Integer hospitalId);
Optional<Doctor> findByHospitalIdAndEmailIgnoreCase(Integer hospitalId, String email);
}
