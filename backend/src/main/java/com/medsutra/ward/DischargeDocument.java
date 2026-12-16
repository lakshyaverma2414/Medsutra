package com.medsutra.ward;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name="discharge_document")
@Getter @Setter @NoArgsConstructor
public class DischargeDocument {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    Integer hospitalId;
    Integer admissionId;
    Integer patientId;
    Integer doctorId;
    String documentNumber;
    LocalDateTime generatedAt = LocalDateTime.now();
    String diagnosis;
    @Column(columnDefinition="text") String treatmentSummary;
    @Column(columnDefinition="text") String dischargeSummary;
    String conditionAtDischarge;
    @Column(columnDefinition="text") String followUpInstructions;
    String status = "FINAL";
    java.math.BigDecimal outstandingBalance = java.math.BigDecimal.ZERO;
    String financialStatus = "PAID";
}
