package com.medsutra.audit;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="audit_log") @Getter @Setter @NoArgsConstructor public class AuditLog { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id; Integer hospitalId; String action; String entityType; String entityId; String details; LocalDateTime createdAt=LocalDateTime.now(); }
