package com.medsutra.ward;
import org.springframework.security.access.prepost.PreAuthorize;

import com.medsutra.common.AuthUtil;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/wards")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
public class WardController {
    final WardRepository wards; final BedRepository beds; final AdmissionRepository admissions; final WardService service; final AuthUtil auth;
    public WardController(WardRepository w,BedRepository b,AdmissionRepository ad,WardService service,AuthUtil auth){wards=w;beds=b;admissions=ad;this.service=service;this.auth=auth;}
    @GetMapping public List<Ward> wards(Authentication x){return wards.findByHospitalId(auth.hospitalId(x));}
    @PostMapping public Ward ward(Authentication x,@RequestBody Ward w){w.setId(null);w.setHospitalId(auth.hospitalId(x));if(w.getCapacity()==null||w.getCapacity()<1)throw new IllegalArgumentException("Ward capacity must be positive");if(w.getDailyRate()==null||w.getDailyRate().signum()<0)throw new IllegalArgumentException("Ward daily rate cannot be negative");return wards.save(w);}
    @GetMapping("/beds") public List<Bed> beds(Authentication x){return beds.findByHospitalId(auth.hospitalId(x));}
    @PostMapping("/beds") public Bed bed(Authentication x,@RequestBody Bed b){b.setId(null);b.setHospitalId(auth.hospitalId(x));if(b.getBedNumber()==null||b.getBedNumber().isBlank())throw new IllegalArgumentException("Bed number is required");if(b.getStatus()==null)b.setStatus("AVAILABLE");return beds.save(b);}
    @GetMapping("/admissions") public List<Admission> admissions(Authentication x){return admissions.findByHospitalIdOrderByAdmittedAtDesc(auth.hospitalId(x));}
    @PostMapping("/admissions") public Admission admit(Authentication x,@RequestBody Admission ad){return service.admit(auth.hospitalId(x),ad);}
    @PatchMapping("/admissions/{id}/discharge") public Admission discharge(Authentication x,@PathVariable Integer id,@RequestBody Map<String,String> b){return service.discharge(auth.hospitalId(x),id,b.get("dischargeSummary"));}
}
