package com.medsutra.lab;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface LabTestRepository extends JpaRepository<LabTest,Integer> {
    List<LabTest> findByHospitalIdAndActiveTrueOrderByTestNameAsc(Integer hospitalId);
    Optional<LabTest> findByHospitalIdAndTestCode(Integer hospitalId,String testCode);
}
