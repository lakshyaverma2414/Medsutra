package com.medsutra.auth;
import com.medsutra.hospital.*; import com.medsutra.resource.*; import com.medsutra.security.JwtService; import com.medsutra.staff.Staff; import com.medsutra.staff.StaffRepository; import jakarta.validation.constraints.*; import lombok.*; import org.springframework.http.*; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/auth") public class AuthController {
 private final HospitalRepository hospitals; private final PasswordEncoder encoder; private final JwtService jwt; private final ResourceRepository resources; private final BloodStockRepository blood; private final StaffRepository staff; private final com.medsutra.patient.PatientAccountRepository patientAccounts; private final com.medsutra.patient.PatientRepository patients;
 public AuthController(HospitalRepository h,PasswordEncoder e,JwtService j,ResourceRepository r,BloodStockRepository b,StaffRepository st, com.medsutra.patient.PatientAccountRepository pa, com.medsutra.patient.PatientRepository pr){hospitals=h;encoder=e;jwt=j;resources=r;blood=b;staff=st;patientAccounts=pa;patients=pr;}
 record Register(@NotBlank String name,@NotBlank @Email String email,@NotBlank String phone,@NotBlank @Size(min=6) String password,String address,Double lat,Double lng){}
 record PatientRegister(@NotNull Integer hospitalId,@NotBlank String name,@NotBlank @Email String email,@NotBlank String phone,@NotBlank @Size(min=6) String password,Integer age,String gender,String bloodGroup){}
 record Login(@NotBlank @Email String email,@NotBlank String password){}
 private Map<String,Object> hospital(Hospital h){return Map.of("id",h.getId(),"name",h.getName(),"email",h.getEmail(),"phone",h.getPhone(),"address",h.getAddress()==null?"":h.getAddress(),"lat",h.getLat()==null?0:h.getLat(),"lng",h.getLng()==null?0:h.getLng());}
 @PostMapping("/register") public ResponseEntity<?> register(@RequestBody @jakarta.validation.Valid Register x){if(hospitals.findByEmail(x.email()).isPresent())return ResponseEntity.badRequest().body(Map.of("message","Email already exists")); Hospital h=new Hospital();h.setName(x.name());h.setEmail(x.email());h.setPhone(x.phone());h.setPassword(encoder.encode(x.password()));h.setAddress(x.address());h.setLat(x.lat());h.setLng(x.lng());h=hospitals.save(h);String[] rs={"ICU_BED","VENTILATOR","GENERAL_BED","OXYGEN_CYLINDER","AMBULANCE"};for(String n:rs){Resource r=new Resource();r.setHospitalId(h.getId());r.setName(n);r.setUnits(0);resources.save(r);}String[] bs={"A_POSITIVE","A_NEGATIVE","B_POSITIVE","B_NEGATIVE","AB_POSITIVE","AB_NEGATIVE","O_POSITIVE","O_NEGATIVE"};for(String g:bs){BloodStock b=new BloodStock();b.setHospitalId(h.getId());b.setBloodGroup(g);b.setUnits(0);blood.save(b);}return ResponseEntity.ok(Map.of("message","Hospital registered successfully","hospital",hospital(h)));}
 @PostMapping("/login") public ResponseEntity<?> login(@RequestBody @jakarta.validation.Valid Login x){Hospital h=hospitals.findByEmail(x.email()).orElseThrow(()->new IllegalArgumentException("Invalid credentials"));if(!encoder.matches(x.password(),h.getPassword()))throw new IllegalArgumentException("Invalid credentials");return ResponseEntity.ok(Map.of("message","Login successful","token",jwt.create(h.getId(),h.getEmail(),"HOSPITAL_ADMIN"),"hospital",hospital(h)));}
 @PostMapping("/patient/register") @org.springframework.transaction.annotation.Transactional public ResponseEntity<?> patientRegister(@RequestBody @jakarta.validation.Valid PatientRegister x){
  if(patientAccounts.findByEmailIgnoreCase(x.email().trim()).isPresent()) throw new IllegalArgumentException("Email already registered");
  Hospital h=hospitals.findById(x.hospitalId()).orElseThrow(()->new IllegalArgumentException("Hospital not found"));
  var p=new com.medsutra.patient.Patient(); p.setHospitalId(h.getId()); p.setName(x.name().trim()); p.setEmail(x.email().trim()); p.setPhone(x.phone().trim()); p.setAge(x.age()); p.setGender(x.gender()); p.setBloodGroup(x.bloodGroup());
  p=patients.save(p);
  var pa=new com.medsutra.patient.PatientAccount(); pa.setHospitalId(h.getId()); pa.setPatientId(p.getId()); pa.setEmail(x.email().trim()); pa.setPassword(encoder.encode(x.password())); pa.setActive(true);
  patientAccounts.save(pa);
  return ResponseEntity.ok(Map.of("message","Patient account created","token",jwt.create(h.getId(),pa.getEmail(),"PATIENT",p.getId()),"patient",Map.of("id",p.getId(),"name",p.getName(),"email",pa.getEmail(),"hospitalId",h.getId()),"hospital",hospital(h)));
 }
 @PostMapping("/patient/login") public ResponseEntity<?> patientLogin(@RequestBody @jakarta.validation.Valid Login x){var pa=patientAccounts.findByEmailIgnoreCase(x.email()).orElseThrow(()->new IllegalArgumentException("Invalid credentials"));if(!pa.isActive()||!encoder.matches(x.password(),pa.getPassword()))throw new IllegalArgumentException("Invalid credentials");var h=hospitals.findById(pa.getHospitalId()).orElseThrow(()->new IllegalArgumentException("Hospital not found"));var p=patients.findById(pa.getPatientId()).orElseThrow(()->new IllegalArgumentException("Patient not found")); return ResponseEntity.ok(Map.of("message","Patient login successful","token",jwt.create(h.getId(),pa.getEmail(),"PATIENT",pa.getPatientId()),"patient",Map.of("id",pa.getPatientId(),"email",pa.getEmail(),"hospitalId",pa.getHospitalId()),"hospital",hospital(h)));}
 @PostMapping("/staff/login") public ResponseEntity<?> staffLogin(@RequestBody @jakarta.validation.Valid Login x){Staff st=staff.findByEmail(x.email()).orElseThrow(()->new IllegalArgumentException("Invalid credentials"));if(!st.isActive()||!encoder.matches(x.password(),st.getPassword()))throw new IllegalArgumentException("Invalid credentials");Hospital h=hospitals.findById(st.getHospitalId()).orElseThrow(()->new IllegalArgumentException("Hospital not found"));return ResponseEntity.ok(Map.of("message","Staff login successful","token",jwt.create(h.getId(),st.getEmail(),st.getRole()),"staff",Map.of("id",st.getId(),"name",st.getName(),"email",st.getEmail(),"role",st.getRole(),"department",st.getDepartment()==null?"":st.getDepartment(),"hospitalId",h.getId()),"hospital",hospital(h)));}
 @GetMapping("/hospitals")
    public List<Map<String, Object>> all() {
        return hospitals.findAll().stream()
                .map(h -> {
                  Map<String, Object> map = new HashMap<>();
                    map.put("id", h.getId());
                    map.put("name", h.getName());
                    map.put("lat", h.getLat() == null ? 0 : h.getLat());
                    map.put("lng", h.getLng() == null ? 0 : h.getLng());
                    return map;
                })
                .toList();
    }
}
