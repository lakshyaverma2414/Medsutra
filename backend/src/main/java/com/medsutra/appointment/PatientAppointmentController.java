package com.medsutra.appointment;

import com.medsutra.common.AuthUtil;
import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import com.medsutra.notification.NotificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/patient-appointments")
@PreAuthorize("hasRole('PATIENT')")
public class PatientAppointmentController {
    private final AppointmentRepository appointments;
    private final DoctorRepository doctors;
    private final DoctorScheduleRepository schedules;
    private final AppointmentService service;
    private final AuthUtil auth;
    private final NotificationService notifications;

    public PatientAppointmentController(AppointmentRepository appointments, DoctorRepository doctors,
                                        DoctorScheduleRepository schedules, AppointmentService service,
                                        AuthUtil auth, NotificationService notifications) {
        this.appointments = appointments; this.doctors = doctors; this.schedules = schedules;
        this.service = service; this.auth = auth; this.notifications = notifications;
    }

    @GetMapping("/doctors")
    public List<Doctor> doctors(Authentication x) {
        return doctors.findByHospitalId(auth.hospitalId(x)).stream()
                .filter(d -> !"INACTIVE".equalsIgnoreCase(d.getStatus()))
                .toList();
    }

    @GetMapping("/doctors/{doctorId}/slots")
    public List<LocalTime> slots(Authentication x, @PathVariable Integer doctorId, @RequestParam LocalDate date) {
        return service.availableSlots(auth.hospitalId(x), doctorId, date);
    }

    @GetMapping("/doctors/{doctorId}/availability")
    public Map<String, Object> availability(
            Authentication x,
            @PathVariable Integer doctorId,
            @RequestParam(required = false) LocalDate date) {
        return service.availabilitySummary(auth.hospitalId(x), doctorId, date);
    }

    @GetMapping
    public List<Appointment> mine(Authentication x) {
        Integer h = auth.hospitalId(x);
        return service.hydrateAll(h, appointments.findByHospitalIdAndPatientIdOrderByAppointmentDateDesc(h, auth.patientId(x)));
    }

    public record BookRequest(Integer doctorId, LocalDate appointmentDate, LocalTime appointmentTime, String reason) {}
    public record RescheduleRequest(LocalDate appointmentDate, LocalTime appointmentTime) {}

    @PostMapping
    public Appointment book(Authentication x, @RequestBody BookRequest req) {
        if (req.doctorId() == null || req.appointmentDate() == null || req.appointmentTime() == null)
            throw new IllegalArgumentException("Doctor, date and time are required");
        Appointment a = new Appointment();
        a.setDoctorId(req.doctorId()); a.setPatientId(auth.patientId(x));
        a.setAppointmentDate(req.appointmentDate()); a.setAppointmentTime(req.appointmentTime());
        a.setReason(req.reason()); a.setStatus("REQUESTED");
        return service.create(auth.hospitalId(x), a);
    }

    @PostMapping("/{id}/cancel")
    public Appointment cancel(Authentication x, @PathVariable Integer id) {
        Appointment a = own(x, id);
        if (Set.of("COMPLETED", "CANCELLED").contains(a.getStatus())) throw new IllegalArgumentException("Appointment cannot be cancelled");
        a.setStatus("CANCELLED");
        Appointment saved = appointments.save(a);
        notifications.info(auth.hospitalId(x), a.getPatientId(), "DOCTOR", "APPOINTMENT_CANCELLED", "Appointment cancelled", "Patient #" + a.getPatientId() + " cancelled appointment #" + a.getId());
        notifications.info(auth.hospitalId(x), a.getPatientId(), "RECEPTIONIST", "APPOINTMENT_CANCELLED", "Appointment cancelled", "Patient #" + a.getPatientId() + " cancelled appointment #" + a.getId());
        return saved;
    }

    @PostMapping("/{id}/reschedule")
    public Appointment reschedule(Authentication x, @PathVariable Integer id, @RequestBody RescheduleRequest req) {
        Appointment a = own(x, id);
        Appointment saved = service.reschedule(auth.hospitalId(x), id, req.appointmentDate(), req.appointmentTime());
        notifications.info(auth.hospitalId(x), a.getPatientId(), "DOCTOR", "APPOINTMENT_RESCHEDULED", "Appointment rescheduled", "Appointment #" + id + " was rescheduled to " + req.appointmentDate() + " at " + req.appointmentTime());
        return saved;
    }

    private Appointment own(Authentication x, Integer id) {
        Appointment a = appointments.findById(id).orElseThrow(() -> new IllegalArgumentException("Appointment not found"));
        if (!Objects.equals(a.getHospitalId(), auth.hospitalId(x)) || !Objects.equals(a.getPatientId(), auth.patientId(x))) throw new IllegalArgumentException("Not authorized");
        return a;
    }
}
