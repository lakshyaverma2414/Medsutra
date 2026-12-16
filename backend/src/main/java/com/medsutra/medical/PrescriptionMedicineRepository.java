package com.medsutra.medical;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface PrescriptionMedicineRepository extends JpaRepository<PrescriptionMedicine,Integer> {
    List<PrescriptionMedicine> findByPrescriptionIdOrderByIdAsc(Integer prescriptionId);
    Optional<PrescriptionMedicine> findByPrescriptionIdAndMedicineId(Integer prescriptionId,Integer medicineId);
}
