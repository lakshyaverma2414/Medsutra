package com.medsutra.pharmacy;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface MedicineRepository extends JpaRepository<Medicine,Integer> {
 List<Medicine> findByHospitalId(Integer hospitalId);
 Optional<Medicine> findFirstByHospitalIdAndNameIgnoreCase(Integer hospitalId,String name);
}
