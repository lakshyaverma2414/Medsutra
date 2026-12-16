package com.medsutra.nursing;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime;
@Entity @Table(name="medication_administration") @Getter @Setter @NoArgsConstructor
public class MedicationAdministration {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer admissionId; Integer patientId; Integer nurseStaffId;
 Integer prescriptionId; Integer medicineId; String medicineName; String dose; String route; String status="GIVEN"; String notes; LocalDateTime administeredAt=LocalDateTime.now();
}
