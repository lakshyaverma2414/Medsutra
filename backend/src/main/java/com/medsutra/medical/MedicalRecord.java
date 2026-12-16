package com.medsutra.medical;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="medical_record") @Getter @Setter @NoArgsConstructor public class MedicalRecord { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer patientId; Integer doctorId; String diagnosis; String symptoms; String vitals; @Column(columnDefinition="text") String clinicalNotes; LocalDate visitDate=LocalDate.now(); LocalDateTime createdAt=LocalDateTime.now(); }
