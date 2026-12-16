package com.medsutra.appointment;

import com.medsutra.common.AuthUtil;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/receptionist-workspace")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','RECEPTIONIST')")
public class ReceptionistWorkspaceController {
    private final AppointmentRepository appointments;
    private final AppointmentService appointmentService;
    private final PatientRepository patients;
    private final AuthUtil auth;

    public ReceptionistWorkspaceController(AppointmentRepository appointments, AppointmentService appointmentService, PatientRepository patients, AuthUtil auth) {
        this.appointments = appointments; this.appointmentService = appointmentService; this.patients = patients; this.auth = auth;
    }

    @GetMapping
    public Map<String,Object> workspace(Authentication x, @RequestParam(required=false) LocalDate date) {
        Integer hospitalId = auth.hospitalId(x); LocalDate d = date == null ? LocalDate.now() : date;
        List<Appointment> list = appointmentService.hydrateAll(hospitalId, appointments.findByHospitalIdAndAppointmentDate(hospitalId, d));
        list.sort(Comparator.comparing(Appointment::getAppointmentTime, Comparator.nullsLast(Comparator.naturalOrder())));
        return Map.of("date", d, "appointments", list, "total", list.size(),
                "checkedIn", list.stream().filter(a -> "CHECKED_IN".equals(a.getStatus())).count(),
                "waiting", list.stream().filter(a -> Set.of("CHECKED_IN","IN_PROGRESS").contains(a.getStatus())).count());
    }

    @PostMapping("/patients")
    public Patient registerPatient(Authentication x, @RequestBody Patient p) {
        if (p.getName() == null || p.getName().isBlank()) throw new IllegalArgumentException("Patient name is required");
        p.setId(null); p.setHospitalId(auth.hospitalId(x)); return patients.save(p);
    }

    @PostMapping("/appointments/{id}/check-in")
    public Appointment checkIn(Authentication x, @PathVariable Integer id) {
        return appointmentService.checkIn(auth.hospitalId(x), id);
    }

    @PostMapping("/appointments/{id}/cancel")
    public Appointment cancel(Authentication x, @PathVariable Integer id) { return appointmentService.updateStatus(auth.hospitalId(x), id, "CANCELLED"); }

    @PostMapping("/appointments/{id}/reschedule")
    public Appointment reschedule(Authentication x, @PathVariable Integer id, @RequestBody Map<String,String> body) {
        if (body == null || body.get("appointmentDate") == null || body.get("appointmentTime") == null) {
            throw new IllegalArgumentException("appointmentDate and appointmentTime are required");
        }
        LocalDate date = LocalDate.parse(body.get("appointmentDate")); java.time.LocalTime time = java.time.LocalTime.parse(body.get("appointmentTime"));
        return appointmentService.reschedule(auth.hospitalId(x), id, date, time);
    }
}
