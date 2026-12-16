package com.medsutra.nursing;
import jakarta.persistence.*; import lombok.*; import java.time.LocalDateTime;
@Entity @Table(name="care_task") @Getter @Setter @NoArgsConstructor
public class CareTask {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer admissionId; Integer patientId; Integer assignedNurseId;
 String taskType; String description; String priority="NORMAL"; String status="PENDING"; LocalDateTime dueAt; LocalDateTime completedAt; LocalDateTime createdAt=LocalDateTime.now();
}
