package com.medsutra.lab;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="lab_report") @Getter @Setter @NoArgsConstructor public class LabReport { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer labOrderId; Integer hospitalId; Integer patientId; String resultSummary; @Column(columnDefinition="text") String reportText; String status="FINAL"; LocalDateTime reportedAt=LocalDateTime.now(); }
