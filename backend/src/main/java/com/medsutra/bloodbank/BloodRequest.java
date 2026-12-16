package com.medsutra.bloodbank;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;

@Entity @Table(name="blood_request") @Getter @Setter @NoArgsConstructor
public class BloodRequest {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
 Integer hospitalId;
 Integer patientId;
 Integer emergencyId;
 String requestedBloodGroup;
 Integer units;
 Integer reservedUnits=0;
 String allocatedDonorGroup;
 String priority="NORMAL";
 String status="REQUESTED";
 String clinicalReason;
 String compatibilityNote;
 LocalDateTime requestedAt=LocalDateTime.now();
 LocalDateTime reservedAt;
 LocalDateTime issuedAt;
 LocalDateTime cancelledAt;
}
