package com.medsutra.appointment;

import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import com.medsutra.notification.NotificationService;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AppointmentService {
    private static final List<DayOfWeek> DEFAULT_CLINIC_DAYS = List.of(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY
    );

    private final AppointmentRepository appointments;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final DoctorScheduleRepository schedules;
    private final NotificationService notifications;

    public AppointmentService(
            AppointmentRepository appointments,
            DoctorRepository doctors,
            PatientRepository patients,
            DoctorScheduleRepository schedules,
            NotificationService notifications) {
        this.appointments = appointments;
        this.doctors = doctors;
        this.patients = patients;
        this.schedules = schedules;
        this.notifications = notifications;
    }

    public List<LocalTime> availableSlots(Integer hospitalId, Integer doctorId, LocalDate date) {
        if (date == null || date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Date cannot be in the past");
        }
        Doctor doctor = doctors.findById(doctorId)
                .orElseThrow(() -> new IllegalArgumentException("Doctor is not available at this hospital"));
        if (!hospitalId.equals(doctor.getHospitalId()) || "INACTIVE".equalsIgnoreCase(doctor.getStatus())) {
            throw new IllegalArgumentException("Doctor is not available at this hospital");
        }

        List<DoctorSchedule> ds = schedules.findByHospitalIdAndDoctorIdAndDayOfWeekAndActiveTrue(
                hospitalId, doctorId, date.getDayOfWeek());
        Set<LocalTime> booked = appointments.findByHospitalIdAndDoctorIdAndAppointmentDate(hospitalId, doctorId, date)
                .stream()
                .filter(a -> !"CANCELLED".equalsIgnoreCase(a.getStatus()))
                .map(Appointment::getAppointmentTime)
                .collect(Collectors.toSet());

        List<LocalTime> result = new ArrayList<>();
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        for (DoctorSchedule s : ds) {
            int mins = s.getSlotMinutes() == null || s.getSlotMinutes() <= 0 ? 30 : s.getSlotMinutes();
            for (LocalTime t = s.getStartTime(); t.isBefore(s.getEndTime()); t = t.plusMinutes(mins)) {
                if (!booked.contains(t) && (date.isAfter(today) || t.isAfter(now))) {
                    result.add(t);
                }
            }
        }
        return result.stream().distinct().sorted().toList();
    }

    public Map<String, Object> availabilitySummary(Integer hospitalId, Integer doctorId, LocalDate requestedDate) {
        LocalDate date = requestedDate == null || requestedDate.isBefore(LocalDate.now())
                ? LocalDate.now()
                : requestedDate;
        List<LocalTime> slots = availableSlots(hospitalId, doctorId, date);

        LocalDate nextDate = null;
        List<LocalTime> nextSlots = List.of();
        if (slots.isEmpty()) {
            for (int offset = 1; offset <= 14; offset++) {
                LocalDate candidate = date.plusDays(offset);
                List<LocalTime> candidateSlots = availableSlots(hospitalId, doctorId, candidate);
                if (!candidateSlots.isEmpty()) {
                    nextDate = candidate;
                    nextSlots = candidateSlots;
                    break;
                }
            }
        } else {
            nextDate = date;
            nextSlots = slots;
        }

        List<DoctorSchedule> weekly = schedules.findByHospitalIdAndDoctorId(hospitalId, doctorId).stream()
                .filter(s -> !Boolean.FALSE.equals(s.getActive()))
                .sorted(Comparator.comparing(DoctorSchedule::getDayOfWeek)
                        .thenComparing(DoctorSchedule::getStartTime))
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", date);
        out.put("slots", slots);
        out.put("nextAvailableDate", nextDate);
        out.put("nextAvailableSlots", nextSlots);
        out.put("weeklyWindows", weekly);
        return out;
    }

    @Transactional
    public void ensureDefaultScheduleForDoctor(Integer hospitalId, Integer doctorId) {
        if (hospitalId == null || doctorId == null) return;
        if (!schedules.findByHospitalIdAndDoctorId(hospitalId, doctorId).isEmpty()) return;
        for (DayOfWeek day : DEFAULT_CLINIC_DAYS) {
            DoctorSchedule morning = new DoctorSchedule();
            morning.setHospitalId(hospitalId);
            morning.setDoctorId(doctorId);
            morning.setDayOfWeek(day);
            morning.setStartTime(LocalTime.of(9, 0));
            morning.setEndTime(LocalTime.of(13, 0));
            morning.setSlotMinutes(30);
            morning.setActive(true);
            schedules.save(morning);
        }
    }

    @Transactional
    public Appointment create(Integer hospitalId, Appointment a) {
        if (a.getAppointmentDate() == null || a.getAppointmentTime() == null) {
            throw new IllegalArgumentException("Appointment date and time are required");
        }
        if (a.getAppointmentDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Appointment date cannot be in the past");
        }
        if (a.getAppointmentDate().isEqual(LocalDate.now())
                && a.getAppointmentTime().isBefore(LocalTime.now().minusMinutes(5))) {
            throw new IllegalArgumentException("Appointment time cannot be in the past");
        }
        if (a.getDoctorId() == null || a.getPatientId() == null) {
            throw new IllegalArgumentException("Doctor and patient are required");
        }

        Doctor d = doctors.findById(a.getDoctorId())
                .orElseThrow(() -> new IllegalArgumentException("Doctor not found"));
        if (!hospitalId.equals(d.getHospitalId())) {
            throw new IllegalArgumentException("Doctor does not belong to this hospital");
        }
        if ("INACTIVE".equalsIgnoreCase(d.getStatus())) {
            throw new IllegalArgumentException("Doctor is currently inactive");
        }
        Patient p = patients.findByIdAndHospitalId(a.getPatientId(), hospitalId)
                .orElseThrow(() -> new IllegalArgumentException("Patient does not belong to this hospital"));
        if (!isWithinSchedule(hospitalId, a.getDoctorId(), a.getAppointmentDate(), a.getAppointmentTime())) {
            throw new IllegalArgumentException("Selected time is outside the doctor's available schedule slots");
        }
        if (!appointments.findByHospitalIdAndDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                hospitalId, a.getDoctorId(), a.getAppointmentDate(), a.getAppointmentTime(), "CANCELLED").isEmpty()) {
            throw new IllegalArgumentException("Appointment slot is already booked");
        }

        if (a.getStatus() == null || a.getStatus().isBlank()) {
            a.setStatus("REQUESTED");
        }
        a.setId(null);
        a.setHospitalId(hospitalId);
        Appointment saved = appointments.save(a);
        saved.setDoctorName(d.getName());
        saved.setPatientName(p.getName());

        notifications.info(hospitalId, a.getPatientId(), "DOCTOR", "APPOINTMENT_CREATED",
                "New appointment", "Appointment requested for " + p.getName() + " on " + a.getAppointmentDate() + " at " + a.getAppointmentTime());
        notifications.info(hospitalId, a.getPatientId(), "RECEPTIONIST", "APPOINTMENT_CREATED",
                "Appointment booked", "Appointment created for " + p.getName() + " with " + d.getName());
        return saved;
    }

    @Transactional
    public Appointment checkIn(Integer hospitalId, Integer id) {
        Appointment a = appointments.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Appointment not found"));
        if (!hospitalId.equals(a.getHospitalId())) {
            throw new IllegalArgumentException("Not authorized");
        }
        if (!Set.of("REQUESTED", "CONFIRMED", "RESCHEDULED").contains(a.getStatus())) {
            throw new IllegalArgumentException("Appointment cannot be checked in from status " + a.getStatus());
        }
        LocalDate today = LocalDate.now();
        if (!today.equals(a.getAppointmentDate())) {
            throw new IllegalArgumentException("Only today's appointments can be checked in");
        }
        int nextQueue = appointments.findByHospitalIdAndAppointmentDate(hospitalId, today).stream()
                .map(Appointment::getQueueNumber)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(0) + 1;
        a.setQueueNumber(nextQueue);
        a.setCheckedInAt(LocalDateTime.now());
        a.setStatus("CHECKED_IN");
        return hydrateSingle(hospitalId, appointments.save(a));
    }

    @Transactional
    public Appointment updateStatus(Integer hospitalId, Integer id, String status) {
        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException("Status is required");
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        Appointment p = appointments.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Appointment not found"));
        if (!hospitalId.equals(p.getHospitalId())) {
            throw new IllegalArgumentException("Not authorized");
        }
        Set<String> allowed = Set.of("REQUESTED", "CONFIRMED", "RESCHEDULED", "CHECKED_IN", "IN_PROGRESS", "COMPLETED", "CANCELLED", "NO_SHOW");
        if (!allowed.contains(normalized)) {
            throw new IllegalArgumentException("Invalid appointment status");
        }
        if (Set.of("COMPLETED", "CANCELLED").contains(p.getStatus())) {
            throw new IllegalArgumentException("Closed appointment cannot be changed");
        }
        p.setStatus(normalized);
        Appointment saved = appointments.save(p);
        if ("CONFIRMED".equals(normalized) || "CANCELLED".equals(normalized)) {
            notifications.info(hospitalId, p.getPatientId(), "RECEPTIONIST", "APPOINTMENT_" + normalized,
                    "Appointment " + normalized.toLowerCase(Locale.ROOT), "Appointment #" + id + " marked " + normalized + ".");
        }
        return hydrateSingle(hospitalId, saved);
    }

    @Transactional
    public Appointment reschedule(Integer hospitalId, Integer id, LocalDate date, LocalTime time) {
        if (date == null || time == null || date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Valid future appointment date and time are required");
        }
        if (date.isEqual(LocalDate.now()) && time.isBefore(LocalTime.now().minusMinutes(5))) {
            throw new IllegalArgumentException("Appointment time cannot be in the past");
        }
        Appointment p = appointments.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Appointment not found"));
        if (!hospitalId.equals(p.getHospitalId())) {
            throw new IllegalArgumentException("Not authorized");
        }
        if (Set.of("COMPLETED", "CANCELLED").contains(p.getStatus())) {
            throw new IllegalArgumentException("Closed appointment cannot be rescheduled");
        }
        if (!isWithinSchedule(hospitalId, p.getDoctorId(), date, time)) {
            throw new IllegalArgumentException("Selected time is outside the doctor's available schedule slots");
        }
        boolean slotTaken = appointments.findByHospitalIdAndDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                        hospitalId, p.getDoctorId(), date, time, "CANCELLED")
                .stream()
                .anyMatch(existing -> !existing.getId().equals(id));
        if (slotTaken) {
            throw new IllegalArgumentException("Appointment slot is already booked");
        }
        p.setAppointmentDate(date);
        p.setAppointmentTime(time);
        p.setQueueNumber(null);
        p.setCheckedInAt(null);
        p.setStatus("RESCHEDULED");
        return hydrateSingle(hospitalId, appointments.save(p));
    }

    public List<Appointment> hydrateAll(Integer hospitalId, List<Appointment> list) {
        if (list == null || list.isEmpty()) return list;
        Map<Integer, String> docNames = doctors.findByHospitalId(hospitalId).stream()
                .collect(Collectors.toMap(Doctor::getId, Doctor::getName, (a, b) -> a));
        Map<Integer, String> patNames = patients.findByHospitalId(hospitalId).stream()
                .collect(Collectors.toMap(Patient::getId, Patient::getName, (a, b) -> a));
        list.forEach(a -> {
            a.setDoctorName(docNames.get(a.getDoctorId()));
            a.setPatientName(patNames.get(a.getPatientId()));
        });
        return list;
    }

    private Appointment hydrateSingle(Integer hospitalId, Appointment a) {
        doctors.findById(a.getDoctorId()).ifPresent(d -> a.setDoctorName(d.getName()));
        patients.findByIdAndHospitalId(a.getPatientId(), hospitalId).ifPresent(p -> a.setPatientName(p.getName()));
        return a;
    }

    private boolean isWithinSchedule(Integer hospitalId, Integer doctorId, LocalDate date, LocalTime time) {
        return schedules.findByHospitalIdAndDoctorIdAndDayOfWeekAndActiveTrue(hospitalId, doctorId, date.getDayOfWeek())
                .stream()
                .anyMatch(s -> {
                    if (time.isBefore(s.getStartTime()) || !time.isBefore(s.getEndTime())) return false;
                    int mins = s.getSlotMinutes() == null || s.getSlotMinutes() <= 0 ? 30 : s.getSlotMinutes();
                    long diff = Duration.between(s.getStartTime(), time).toMinutes();
                    return diff >= 0 && diff % mins == 0;
                });
    }
}
