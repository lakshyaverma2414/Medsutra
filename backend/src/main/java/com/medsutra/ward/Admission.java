package com.medsutra.ward;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="admission") @Getter @Setter @NoArgsConstructor
public class Admission {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
 Integer hospitalId; Integer patientId; Integer bedId; Integer emergencyId; Integer nurseStaffId;
 String admissionType; String status="ADMITTED"; LocalDateTime admittedAt=LocalDateTime.now(); LocalDateTime dischargedAt;
 String dischargeSummary; String diagnosis; @Column(columnDefinition="text") String treatmentSummary; String conditionAtDischarge; @Column(columnDefinition="text") String followUpInstructions;
}
