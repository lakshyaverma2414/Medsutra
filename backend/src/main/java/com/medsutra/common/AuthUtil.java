package com.medsutra.common;
import org.springframework.security.core.Authentication; import org.springframework.stereotype.Component;
@Component public class AuthUtil {public Integer hospitalId(Authentication a){if(a==null||a.getPrincipal()==null)throw new IllegalArgumentException("Authentication required");return(Integer)a.getPrincipal();}
 public String role(Authentication a){if(a==null||a.getAuthorities()==null)throw new IllegalArgumentException("Authentication required");return a.getAuthorities().stream().findFirst().map(x->x.getAuthority().replaceFirst("^ROLE_","" )).orElse("HOSPITAL_ADMIN");}
 public Integer patientId(Authentication a){ if(a==null || !(a.getDetails() instanceof io.jsonwebtoken.Claims c) || c.get("patientId")==null) throw new IllegalArgumentException("Patient authentication required"); return Integer.valueOf(String.valueOf(c.get("patientId"))); }
 public String email(Authentication a){ if(a==null||a.getDetails()==null) return null; if(a.getDetails() instanceof io.jsonwebtoken.Claims c) return c.get("email", String.class); return String.valueOf(a.getDetails()); }
 public boolean isPatient(Authentication a){return "PATIENT".equals(role(a));}
 public boolean isAdmin(Authentication a){return "HOSPITAL_ADMIN".equals(role(a));}
}
