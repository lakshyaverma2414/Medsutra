package com.medsutra.patient;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="Patient") @Getter @Setter @NoArgsConstructor public class Patient { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; String name; Integer age; String bloodGroup; String phone; String condition; @Column(name="hospitalId") Integer hospitalId; String email; String gender; String address; String allergies; String emergencyContact; String medicalHistory; LocalDate dateOfBirth; LocalDateTime createdAt=LocalDateTime.now(); }
