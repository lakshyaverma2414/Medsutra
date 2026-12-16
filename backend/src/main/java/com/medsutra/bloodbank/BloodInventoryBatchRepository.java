package com.medsutra.bloodbank;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface BloodInventoryBatchRepository extends JpaRepository<BloodInventoryBatch,Integer> {
 List<BloodInventoryBatch> findByHospitalIdOrderByExpiryDateAsc(Integer hospitalId);
 List<BloodInventoryBatch> findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(Integer hospitalId,String bloodGroup);
}
