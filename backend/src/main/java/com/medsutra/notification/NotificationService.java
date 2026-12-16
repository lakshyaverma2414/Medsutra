package com.medsutra.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
public class NotificationService {
    private final NotificationRepository notifications;
    public NotificationService(NotificationRepository notifications){ this.notifications=notifications; }

    @Transactional
    public Notification create(Integer hospitalId, Integer patientId, String targetRole, String type, String title, String message, String priority){
        Notification n=new Notification();
        n.setHospitalId(hospitalId); n.setPatientId(patientId); n.setTargetRole(targetRole);
        n.setType(type); n.setTitle(title); n.setMessage(message); n.setPriority(priority==null?"NORMAL":priority);
        n.setCreatedAt(LocalDateTime.now());
        return notifications.save(n);
    }
    public Notification info(Integer h,Integer p,String role,String type,String title,String message){return create(h,p,role,type,title,message,"NORMAL");}
    public Notification critical(Integer h,Integer p,String role,String type,String title,String message){return create(h,p,role,type,title,message,"HIGH");}
}
