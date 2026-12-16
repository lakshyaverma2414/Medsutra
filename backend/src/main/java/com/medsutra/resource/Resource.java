package com.medsutra.resource;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="Resource") @Getter @Setter @NoArgsConstructor public class Resource { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; @Column(name="hospitalId") Integer hospitalId; String name; Integer units; LocalDateTime updatedAt; @PreUpdate @PrePersist void touch(){updatedAt=LocalDateTime.now();} }
