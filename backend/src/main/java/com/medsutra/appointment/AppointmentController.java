package com.medsutra.appointment;

import com.medsutra.common.AuthUtil;
import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/appointments")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST')")
public class AppointmentController {
    private final AppointmentRepository r;
    private final DoctorScheduleRepository schedules;
    private final DoctorRepository doctors;
    private final AppointmentService service;
    private final AuthUtil auth;

    public AppointmentController(
            AppointmentRepository r,
            DoctorScheduleRepository schedules,
            DoctorRepository doctors,
            AppointmentService service,
            AuthUtil auth) {
        this.r = r;
        this.schedules = schedules;
        this.doctors = doctors;
        this.service = service;
        this.auth = auth;
    }

    @GetMapping
    public List<Appointment> all(Authentication x) {
        Integer h = auth.hospitalId(x);
        List<Appointment> list = new ArrayList<>(r.findByHospitalIdOrderByAppointmentDateAscAppointmentTimeAsc(h));
        list.sort(Comparator.comparing(Appointment::getAppointmentDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(Appointment::getAppointmentTime, Comparator.nullsLast(Comparator.naturalOrder())));
        return service.hydrateAll(h, list);
    }

    @GetMapping("/date/{date}")
    public List<Appointment> byDate(Authentication x, @PathVariable LocalDate date) {
        Integer h = auth.hospitalId(x);
        return service.hydrateAll(h, r.findByHospitalIdAndAppointmentDate(h, date));
    }

    @GetMapping("/doctor/{doctorId}")
    public List<Appointment> byDoctor(Authentication x, @PathVariable Integer doctorId) {
        Integer h = auth.hospitalId(x);
        return service.hydrateAll(h, r.findByHospitalIdAndDoctorId(h, doctorId));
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

    @PostMapping
    public Appointment create(Authentication x, @RequestBody Appointment p) {
        return service.create(auth.hospitalId(x), p);
    }

    @PatchMapping("/{id}/status")
    public Appointment status(Authentication x, @PathVariable Integer id, @RequestBody Map<String, String> b) {
        return service.updateStatus(auth.hospitalId(x), id, b.get("status"));
    }

    @PostMapping("/{id}/check-in")
    public Appointment checkIn(Authentication x, @PathVariable Integer id) {
        return service.checkIn(auth.hospitalId(x), id);
    }

    @PostMapping("/{id}/reschedule")
    public Appointment reschedule(Authentication x, @PathVariable Integer id, @RequestBody Map<String, String> body) {
        if (body == null || body.get("appointmentDate") == null || body.get("appointmentTime") == null) {
            throw new IllegalArgumentException("appointmentDate and appointmentTime are required");
        }
        return service.reschedule(
                auth.hospitalId(x),
                id,
                LocalDate.parse(body.get("appointmentDate")),
                LocalTime.parse(body.get("appointmentTime"))
        );
    }

    @GetMapping("/schedules")
    public List<DoctorSchedule> schedules(Authentication x) {
        return schedules.findByHospitalIdOrderByDoctorIdAscDayOfWeekAscStartTimeAsc(auth.hospitalId(x));
    }

    @PostMapping("/schedules")
    public DoctorSchedule schedule(Authentication x, @RequestBody DoctorSchedule s) {
        Integer hospitalId = auth.hospitalId(x);
        if (s.getDoctorId() == null || s.getDayOfWeek() == null) {
            throw new IllegalArgumentException("Doctor and dayOfWeek are required");
        }
        Doctor d = doctors.findById(s.getDoctorId())
                .orElseThrow(() -> new IllegalArgumentException("Doctor not found"));
        if (!hospitalId.equals(d.getHospitalId())) {
            throw new IllegalArgumentException("Doctor does not belong to hospital");
        }
        if (s.getStartTime() == null || s.getEndTime() == null || !s.getStartTime().isBefore(s.getEndTime())) {
            throw new IllegalArgumentException("Invalid schedule time range");
        }
        s.setId(null);
        s.setHospitalId(hospitalId);
        if (s.getSlotMinutes() == null || s.getSlotMinutes() <= 0) {
            s.setSlotMinutes(30);
        }
        if (s.getActive() == null) {
            s.setActive(true);
        }
        return schedules.save(s);
    }

    @PatchMapping("/schedules/{id}")
    public DoctorSchedule updateSchedule(Authentication x, @PathVariable Integer id, @RequestBody DoctorSchedule incoming) {
        DoctorSchedule s = schedules.findById(id).orElseThrow(() -> new IllegalArgumentException("Schedule not found"));
        if (!s.getHospitalId().equals(auth.hospitalId(x))) {
            throw new IllegalArgumentException("Not authorized");
        }
        if (incoming.getStartTime() != null) s.setStartTime(incoming.getStartTime());
        if (incoming.getEndTime() != null) s.setEndTime(incoming.getEndTime());
        if (!s.getStartTime().isBefore(s.getEndTime())) {
            throw new IllegalArgumentException("Invalid schedule time range");
        }
        if (incoming.getSlotMinutes() != null && incoming.getSlotMinutes() > 0) s.setSlotMinutes(incoming.getSlotMinutes());
        if (incoming.getActive() != null) s.setActive(incoming.getActive());
        return schedules.save(s);
    }
}
