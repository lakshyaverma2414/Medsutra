package com.medsutra.pharmacy;
import org.springframework.security.access.prepost.PreAuthorize;

import com.medsutra.common.AuthUtil;
import com.medsutra.notification.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/pharmacy")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','PHARMACIST')")
public class PharmacyController {
    private final MedicineRepository medicines; private final AuthUtil auth; private final PharmacyService service; private final NotificationService notifications;
    public PharmacyController(MedicineRepository medicines,AuthUtil auth,PharmacyService service,NotificationService notifications){this.medicines=medicines;this.auth=auth;this.service=service;this.notifications=notifications;}
    @GetMapping("/medicines") public List<Medicine> all(Authentication x){return medicines.findByHospitalId(auth.hospitalId(x));}
    @PostMapping("/medicines") public Medicine create(Authentication x,@RequestBody Medicine m){m.setId(null);m.setHospitalId(auth.hospitalId(x));return medicines.save(m);}
    @PatchMapping("/medicines/{id}/stock") public Medicine stock(Authentication x,@PathVariable Integer id,@RequestBody Map<String,Integer> b){Medicine m=medicines.findById(id).orElseThrow();if(!auth.hospitalId(x).equals(m.getHospitalId()))throw new IllegalArgumentException("Not authorized");m.setStock(Math.max(0,b.getOrDefault("stock",0))); Medicine saved=medicines.save(m); if(saved.getReorderLevel()!=null && saved.getStock()!=null && saved.getStock()<=saved.getReorderLevel()) notifications.critical(saved.getHospitalId(),null,"PHARMACIST","LOW_STOCK","Low medicine stock","Stock for "+saved.getName()+" is "+saved.getStock()+"; reorder level is "+saved.getReorderLevel()+"."); return saved;}
    @PostMapping("/prescriptions/{prescriptionId}/dispense") public PharmacyService.DispenseResult dispense(Authentication x,@PathVariable Integer prescriptionId,@RequestBody List<PharmacyService.DispenseItem> items)throws Exception{return service.dispense(auth.hospitalId(x),prescriptionId,items);}
}
