package com.medsutra.notification;
import com.medsutra.common.AuthUtil; import org.springframework.security.access.prepost.PreAuthorize; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.time.*; import java.util.*;
@RestController @RequestMapping("/notifications") @PreAuthorize("isAuthenticated()")
public class NotificationController {
 final NotificationRepository r; final AuthUtil a; NotificationController(NotificationRepository r,AuthUtil a){this.r=r;this.a=a;}
 @GetMapping public List<Notification> all(Authentication x){Integer h=a.hospitalId(x); if(a.isAdmin(x)) return r.findByHospitalIdOrderByCreatedAtDesc(h); String role=a.role(x); List<Notification> all=r.findByHospitalIdOrderByCreatedAtDesc(h); return all.stream().filter(n->n.getTargetRole()==null || n.getTargetRole().equals(role)).toList();}
 @GetMapping("/unread-count") public Map<String,Object> unread(Authentication x){Integer h=a.hospitalId(x); long count; if(a.isAdmin(x)) count=r.countByHospitalIdAndReadAtIsNull(h); else count=r.findByHospitalIdAndReadAtIsNullOrderByCreatedAtDesc(h).stream().filter(n->n.getTargetRole()==null||n.getTargetRole().equals(a.role(x))).count(); return Map.of("count",count);}
 @PatchMapping("/{id}/read") public Notification read(Authentication x,@PathVariable Integer id){Notification n=r.findById(id).orElseThrow(); if(!n.getHospitalId().equals(a.hospitalId(x)))throw new IllegalArgumentException("Not authorized"); if(!a.isAdmin(x)&&n.getTargetRole()!=null&&!n.getTargetRole().equals(a.role(x)))throw new IllegalArgumentException("Not authorized"); n.setReadAt(LocalDateTime.now()); return r.save(n);}
}
