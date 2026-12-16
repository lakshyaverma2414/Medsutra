package com.medsutra.ward;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="ward") @Getter @Setter @NoArgsConstructor public class Ward { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; String name; String type; Integer capacity; String status="ACTIVE"; java.math.BigDecimal dailyRate=java.math.BigDecimal.ZERO; }
