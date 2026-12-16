package com.medsutra.doctor;

import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.appointment.AppointmentService;
import com.medsutra.common.AuthUtil;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/doctor-workspace")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR')")
public class DoctorWorkspaceController {
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final AppointmentService appointmentService;
    private final PatientRepository patients;
    private final AuthUtil auth;

    public DoctorWorkspaceController(DoctorRepository doctors, AppointmentRepository appointments,
                                     AppointmentService appointmentService,
                                     PatientRepository patients, AuthUtil auth) {
        this.doctors = doctors; this.appointments = appointments; this.appointmentService = appointmentService; this.patients = patients; this.auth = auth;
    }

    @GetMapping
    public Workspace workspace(Authentication authentication, @RequestParam(required = false) LocalDate date) {
        Integer hospitalId = auth.hospitalId(authentication);
        String email = auth.email(authentication);
        if (email == null || email.isBlank()) throw new IllegalArgumentException("Doctor email is unavailable in the authentication token");
        Doctor doctor = doctors.findByHospitalIdAndEmailIgnoreCase(hospitalId, email)
                .orElseGet(() -> {
                    if (auth.isAdmin(authentication)) {
                        return doctors.findByHospitalId(hospitalId).stream().findFirst()
                                .orElseThrow(() -> new IllegalArgumentException("No doctors available in this hospital"));
                    }
                    throw new IllegalArgumentException("Doctor profile is not linked to this staff account");
                });
        LocalDate target = date == null ? LocalDate.now() : date;
        List<Appointment> appts = appointmentService.hydrateAll(
                hospitalId,
                appointments.findByHospitalIdAndDoctorIdAndAppointmentDate(hospitalId, doctor.getId(), target));
        return new Workspace(doctor, target, appts);
    }

    @GetMapping("/patients/{patientId}")
    public Patient patient(Authentication authentication, @PathVariable Integer patientId) {
        Integer hospitalId = auth.hospitalId(authentication);
        Patient patient = patients.findById(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        if (!hospitalId.equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return patient;
    }

    public record Workspace(Doctor doctor, LocalDate date, List<Appointment> appointments) {}
}
