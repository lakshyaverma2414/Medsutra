package com.medsutra.patient;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/patient-portal")
@PreAuthorize("hasRole('PATIENT')")
public class PatientPortalController {
    private final PatientRepository patients; private final PatientProfileController profiles; private final AuthUtil auth;
    public PatientPortalController(PatientRepository p, PatientProfileController pr, AuthUtil a){patients=p;profiles=pr;auth=a;}
    @GetMapping("/profile") public PatientProfileController.PatientProfile profile(Authentication a){
        return profiles.profile(a, auth.patientId(a));
    }
    @PatchMapping("/profile") public Patient update(Authentication a,@RequestBody PatientProfileController.ProfileUpdate request){
        return profiles.updateProfile(a, auth.patientId(a), request);
    }
    @GetMapping("/me") public Map<String,Object> me(Authentication a){
        Patient p=patients.findById(auth.patientId(a)).orElseThrow(()->new IllegalArgumentException("Patient not found"));
        if(!Integer.valueOf(auth.hospitalId(a)).equals(p.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return Map.of("id",p.getId(),"name",p.getName(),"email",p.getEmail()==null?"":p.getEmail(),"hospitalId",p.getHospitalId());
    }
}
