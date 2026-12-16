package com.medsutra.ambulance;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AmbulanceRepository extends JpaRepository<Ambulance,Integer> {
    List<Ambulance> findByHospitalIdOrderByIdAsc(Integer hospitalId);
    List<Ambulance> findByHospitalId(Integer hospitalId);
    List<Ambulance> findByHospitalIdAndStatusOrderByIdAsc(Integer hospitalId,String status);
    Optional<Ambulance> findByIdAndHospitalId(Integer id,Integer hospitalId);
    Optional<Ambulance> findFirstByHospitalIdAndEmergencyId(Integer hospitalId,Integer emergencyId);
}
