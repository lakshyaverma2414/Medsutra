package com.medsutra.emergency;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface HospitalUserEmergencyRepository extends JpaRepository<HospitalUserEmergency, Integer> {List<HospitalUserEmergency> findByHospitalIdAndActive(Integer hospitalId,Boolean active);
}
