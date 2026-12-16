package com.medsutra.notification;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="notification",indexes=@Index(name="idx_notification_hospital",columnList="hospitalId,readAt")) @Getter @Setter @NoArgsConstructor
public class Notification {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
 Integer hospitalId; Integer patientId; String targetRole; String type; String title;
 @Column(columnDefinition="text") String message;
 String priority="NORMAL"; LocalDateTime readAt; LocalDateTime createdAt=LocalDateTime.now();
}
