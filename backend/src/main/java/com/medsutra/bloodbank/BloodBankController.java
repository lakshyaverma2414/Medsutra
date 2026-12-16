package com.medsutra.bloodbank;

import com.medsutra.common.AuthUtil;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/blood-bank")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR','BLOOD_BANK_STAFF')")
public class BloodBankController {
 private final BloodBankService service; private final AuthUtil auth;
 public BloodBankController(BloodBankService service,AuthUtil auth){this.service=service;this.auth=auth;}
 @GetMapping("/inventory") public List<BloodInventoryBatch> inventory(Authentication x){return service.inventory(auth.hospitalId(x));}
 @PostMapping("/inventory") @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','BLOOD_BANK_STAFF')") public BloodInventoryBatch receive(Authentication x,@RequestBody BloodInventoryBatch b){return service.receive(auth.hospitalId(x),b);}
 @GetMapping("/requests") public List<BloodRequest> requests(Authentication x){return service.requests(auth.hospitalId(x));}
 @GetMapping("/patients/{patientId}/requests") public List<BloodRequest> patientRequests(Authentication x,@PathVariable Integer patientId){return service.patientRequests(auth.hospitalId(x),patientId);}
 @PostMapping("/requests") public BloodRequest create(Authentication x,@RequestBody BloodRequest r){return service.createRequest(auth.hospitalId(x),r);}
 @PostMapping("/requests/{id}/reserve") public BloodRequest reserve(Authentication x,@PathVariable Integer id){return service.reserve(auth.hospitalId(x),id);}
 @PostMapping("/requests/{id}/issue") public BloodRequest issue(Authentication x,@PathVariable Integer id){return service.issue(auth.hospitalId(x),id);}
 @PostMapping("/requests/{id}/reject") public BloodRequest reject(Authentication x,@PathVariable Integer id){return service.reject(auth.hospitalId(x),id);}
 @PostMapping("/requests/{id}/cancel") public BloodRequest cancel(Authentication x,@PathVariable Integer id){return service.cancel(auth.hospitalId(x),id);}
}
