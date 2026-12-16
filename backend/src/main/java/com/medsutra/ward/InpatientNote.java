package com.medsutra.ward;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name="inpatient_note")
@Getter @Setter @NoArgsConstructor
public class InpatientNote {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    Integer hospitalId;
    Integer admissionId;
    Integer patientId;
    Integer doctorId;
    String noteType="PROGRESS";
    @Column(columnDefinition="text") String note;
    LocalDateTime createdAt=LocalDateTime.now();
}
