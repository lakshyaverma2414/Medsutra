package com.medsutra.resource;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BloodStockRepository extends JpaRepository<BloodStock, Integer> {List<BloodStock> findByHospitalId(Integer hospitalId); Optional<BloodStock> findByHospitalIdAndBloodGroup(Integer hospitalId,String bloodGroup);
}
