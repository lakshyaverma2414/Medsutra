package com.medsutra.doctor;
import org.springframework.security.access.prepost.PreAuthorize;
import com.medsutra.common.AuthUtil; import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import java.util.*;
import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.appointment.AppointmentService;
import com.medsutra.appointment.DoctorSchedule;
import com.medsutra.appointment.DoctorScheduleRepository;
import java.time.LocalDate;
@RestController @RequestMapping("/doctors") @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','RECEPTIONIST')")
public class DoctorController {final DoctorRepository r;final AuthUtil a; final AppointmentRepository appointments; final DoctorScheduleRepository schedules; final AppointmentService appointmentService; DoctorController(DoctorRepository r,AuthUtil a,AppointmentRepository appointments,DoctorScheduleRepository schedules,AppointmentService appointmentService){this.r=r;this.a=a;this.appointments=appointments;this.schedules=schedules;this.appointmentService=appointmentService;}
 @GetMapping("/me/workspace") @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR')")
 public DoctorWorkspace workspace(Authentication x, @RequestParam(required=false) LocalDate date){
   Integer hospitalId=a.hospitalId(x); String email=a.email(x);
   if(email==null || email.isBlank()) throw new IllegalArgumentException("Authenticated doctor email is unavailable");
   Doctor d=r.findByHospitalIdAndEmailIgnoreCase(hospitalId,email).orElseThrow(() -> new IllegalArgumentException("Doctor profile not linked to this staff account"));
   LocalDate target=date==null?LocalDate.now():date;
   return new DoctorWorkspace(d, target, appointments.findByHospitalIdAndDoctorIdAndAppointmentDate(hospitalId,d.getId(),target), schedules.findByHospitalIdAndDoctorId(hospitalId,d.getId()));
 }
 public record DoctorWorkspace(Doctor doctor, LocalDate date, List<Appointment> appointments, List<DoctorSchedule> schedules) {}
 @GetMapping public List<Doctor> all(Authentication x){return r.findByHospitalId(a.hospitalId(x));} @GetMapping("/{id}") public Doctor one(Authentication x,@PathVariable Integer id){Doctor d=r.findById(id).orElseThrow();if(!d.getHospitalId().equals(a.hospitalId(x)))throw new IllegalArgumentException("Not authorized");return d;} @PostMapping public Doctor create(Authentication x,@RequestBody Doctor d){d.setId(null);d.setHospitalId(a.hospitalId(x));Doctor saved=r.save(d);appointmentService.ensureDefaultScheduleForDoctor(saved.getHospitalId(),saved.getId());return saved;}}
