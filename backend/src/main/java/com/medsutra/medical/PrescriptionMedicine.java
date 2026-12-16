package com.medsutra.medical;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name="prescription_medicine", uniqueConstraints=@UniqueConstraint(columnNames={"prescriptionId","medicineId"}))
@Getter @Setter @NoArgsConstructor
public class PrescriptionMedicine {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    Integer prescriptionId;
    Integer medicineId;
    Integer quantity;
    Integer dispensedQuantity=0;
    String dosage;
    String frequency;
    Integer durationDays;
}
