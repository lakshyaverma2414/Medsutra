package com.medsutra.emergency;
import jakarta.persistence.*; import lombok.*; import java.time.*; import java.util.Map;
@Entity @Table(name="FeatureEmergency") @Getter @Setter @NoArgsConstructor
public class Emergency {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
 String type; String priority; String status; String additionalInfo;
 @Column(name="createdById") Integer createdById; @Column(name="acceptedById") Integer acceptedById;
 Integer patientId; Integer admissionId; Integer ambulanceId;
 LocalDateTime createdAt=LocalDateTime.now();
 @Transient Map<String, Object> createdBy;
 @Transient Map<String, Object> acceptedBy;
 @Transient Map<String, Object> ambulance;
}
