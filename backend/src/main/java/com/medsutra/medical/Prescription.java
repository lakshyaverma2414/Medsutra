package com.medsutra.medical;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="prescription") @Getter @Setter @NoArgsConstructor public class Prescription { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer patientId; Integer doctorId; Integer appointmentId; String diagnosis; @Column(columnDefinition="text") String medicinesJson; String instructions; LocalDate followUpDate; LocalDateTime createdAt=LocalDateTime.now(); }
