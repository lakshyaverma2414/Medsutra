package com.medsutra.transfer;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.*; import lombok.*; import java.time.*; import java.util.Map;
@Entity @Table(name="FeatureBloodNetworkTransfer") @Getter @Setter @NoArgsConstructor public class BloodNetworkTransfer { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; String bloodGroup; Integer units; @Column(name="fromHospitalId") Integer fromHospitalId; @JsonAlias("requestedFrom") @Column(name="toHospitalId") Integer toHospitalId; String status; String progress; LocalDateTime createdAt=LocalDateTime.now(); @Transient Map<String, Object> fromHospital; @Transient Map<String, Object> toHospital; }
