package com.medsutra.nursing;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime;
@Entity @Table(name="nursing_observation") @Getter @Setter @NoArgsConstructor
public class NursingObservation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer admissionId; Integer patientId; Integer nurseStaffId;
 String temperature; String bloodPressure; String pulse; String respiratoryRate; String oxygenSaturation; String painScore;
 @Column(columnDefinition="text") String notes; LocalDateTime recordedAt=LocalDateTime.now();
}
