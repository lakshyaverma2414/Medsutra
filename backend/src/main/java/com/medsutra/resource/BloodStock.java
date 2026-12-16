package com.medsutra.resource;
import jakarta.persistence.*; import lombok.*; import java.util.Map;
@Entity @Table(name="BloodStock") @Getter @Setter @NoArgsConstructor public class BloodStock { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; @Column(name="hospitalId") Integer hospitalId; @Column(name="bloodGroup") String bloodGroup; Integer units; @Transient Map<String, Object> hospital; }
