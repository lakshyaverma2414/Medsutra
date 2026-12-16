package com.medsutra.notification;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification,Integer> {
 List<Notification> findByHospitalIdOrderByCreatedAtDesc(Integer hospitalId);
 List<Notification> findByHospitalIdAndTargetRoleOrderByCreatedAtDesc(Integer hospitalId,String targetRole);
 List<Notification> findByHospitalIdAndReadAtIsNullOrderByCreatedAtDesc(Integer hospitalId);
 long countByHospitalIdAndReadAtIsNull(Integer hospitalId);
}
