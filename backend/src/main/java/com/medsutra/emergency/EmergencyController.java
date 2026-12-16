package com.medsutra.emergency;

import com.medsutra.ambulance.Ambulance;
import com.medsutra.ambulance.AmbulanceRepository;
import com.medsutra.ambulance.AmbulanceService;
import com.medsutra.common.AuthUtil;
import com.medsutra.common.DtoLookup;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.notification.NotificationService;
import com.medsutra.patient.PatientRepository;
import com.medsutra.ward.Admission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/emergencies")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
public class EmergencyController {
    private static final Set<String> VALID_PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL", "NORMAL");

    private final EmergencyRepository emergencies;
    private final PatientRepository patients;
    private final HospitalRepository hospitals;
    private final AmbulanceRepository ambulances;
    private final AmbulanceService ambulanceService;
    private final AuthUtil auth;
    private final EmergencyAdmissionService admissions;
    private final NotificationService notifications;

    public EmergencyController(
            EmergencyRepository emergencies,
            PatientRepository patients,
            HospitalRepository hospitals,
            AmbulanceRepository ambulances,
            AmbulanceService ambulanceService,
            AuthUtil auth,
            EmergencyAdmissionService admissions,
            NotificationService notifications) {
        this.emergencies = emergencies;
        this.patients = patients;
        this.hospitals = hospitals;
        this.ambulances = ambulances;
        this.ambulanceService = ambulanceService;
        this.auth = auth;
        this.admissions = admissions;
        this.notifications = notifications;
    }

    public record CreateEmergencyRequest(
            @NotBlank String type,
            String priority,
            String additionalInfo,
            Integer patientId) {}

    public record AssignAmbulanceRequest(Integer ambulanceId, String preferredType) {}

    @GetMapping
    public List<Emergency> all(Authentication x) {
        var hospitalMap = DtoLookup.hospitalSummaries(hospitals);
        var ambulanceMap = ambulances.findAll().stream()
                .collect(Collectors.toMap(Ambulance::getId, DtoLookup::ambulanceSummary, (a, b) -> a));
        List<Emergency> list = emergencies.findAllByOrderByCreatedAtDesc();
        list.forEach(e -> hydrate(e, hospitalMap, ambulanceMap));
        return list;
    }

    @PostMapping
    @Transactional
    public Emergency create(Authentication x, @RequestBody @Valid CreateEmergencyRequest req) {
        Integer hospitalId = auth.hospitalId(x);
        if (req.patientId() != null && patients.findByIdAndHospitalId(req.patientId(), hospitalId).isEmpty()) {
            throw new IllegalArgumentException("Patient does not belong to this hospital");
        }

        String priority = req.priority() == null || req.priority().isBlank()
                ? "HIGH"
                : req.priority().trim().toUpperCase(Locale.ROOT);
        if (!VALID_PRIORITIES.contains(priority)) {
            throw new IllegalArgumentException("Invalid priority: " + priority);
        }

        Emergency e = new Emergency();
        e.setType(req.type().trim());
        e.setPriority(priority);
        e.setAdditionalInfo(req.additionalInfo());
        e.setPatientId(req.patientId());
        e.setCreatedById(hospitalId);
        e.setAcceptedById(null);
        e.setAdmissionId(null);
        e.setAmbulanceId(null);
        e.setStatus("PENDING");
        Emergency saved = emergencies.save(e);

        notifications.critical(
                hospitalId,
                saved.getPatientId(),
                "EMERGENCY_COORDINATOR",
                "EMERGENCY_CREATED",
                "Emergency request raised",
                "Emergency #" + saved.getId() + " (" + saved.getType() + ", " + priority + ") is awaiting response."
        );
        return hydrateSingle(saved);
    }

    @PatchMapping("/{id}/accept")
    @Transactional
    public Emergency accept(Authentication x, @PathVariable Integer id) {
        Integer hospitalId = auth.hospitalId(x);
        Emergency e = emergencies.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency not found"));

        if (!"PENDING".equals(e.getStatus())) {
            throw new IllegalArgumentException("Only pending emergencies can be accepted");
        }

        e.setAcceptedById(hospitalId);
        e.setStatus("ACCEPTED");
        Emergency saved = emergencies.save(e);

        if ("AMBULANCE".equalsIgnoreCase(saved.getType()) && !ambulances.findByHospitalIdAndStatusOrderByIdAsc(hospitalId, "AVAILABLE").isEmpty()) {
            ambulanceService.autoDispatch(hospitalId, saved.getId(), "ALS");
            saved = emergencies.findById(saved.getId()).orElse(saved);
        }

        notifications.critical(
                hospitalId,
                e.getPatientId(),
                "NURSE",
                "EMERGENCY_ACCEPTED",
                "Emergency accepted",
                "Emergency #" + id + " has been accepted and needs coordination."
        );
        notifications.critical(
                hospitalId,
                e.getPatientId(),
                "EMERGENCY_COORDINATOR",
                "EMERGENCY_ACCEPTED",
                "Emergency accepted",
                "Emergency #" + id + " is now assigned to this hospital."
        );
        return hydrateSingle(saved);
    }

    @PostMapping("/{id}/assign-ambulance")
    @Transactional
    public Emergency assignAmbulance(
            Authentication x,
            @PathVariable Integer id,
            @RequestBody(required = false) AssignAmbulanceRequest req) {
        Integer hospitalId = auth.hospitalId(x);
        if (req != null && req.ambulanceId() != null) {
            ambulanceService.dispatch(hospitalId, req.ambulanceId(), id);
        } else {
            ambulanceService.autoDispatch(hospitalId, id, req == null ? null : req.preferredType());
        }
        Emergency updated = emergencies.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency not found"));
        return hydrateSingle(updated);
    }

    @PostMapping("/{id}/admit")
    public Admission admit(
            Authentication x,
            @PathVariable Integer id,
            @RequestBody EmergencyAdmissionService.EmergencyAdmissionRequest request) {
        return admissions.admit(auth.hospitalId(x), id, request);
    }

    @PatchMapping("/{id}/resolve")
    @Transactional
    public Emergency resolve(Authentication x, @PathVariable Integer id) {
        Integer hospitalId = auth.hospitalId(x);
        Emergency e = emergencies.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency not found"));
        if (!hospitalId.equals(e.getAcceptedById()) && !hospitalId.equals(e.getCreatedById())) {
            throw new IllegalArgumentException("Not authorized");
        }
        if ("RESOLVED".equals(e.getStatus())) {
            throw new IllegalArgumentException("Emergency is already resolved");
        }
        e.setStatus("RESOLVED");
        return hydrateSingle(emergencies.save(e));
    }

    private Emergency hydrateSingle(Emergency e) {
        var hospitalMap = DtoLookup.hospitalSummaries(hospitals);
        Map<Integer, Map<String, Object>> ambulanceMap = e.getAmbulanceId() == null
                ? Map.of()
                : ambulances.findById(e.getAmbulanceId())
                        .map(a -> Map.of(a.getId(), DtoLookup.ambulanceSummary(a)))
                        .orElse(Map.of());
        return hydrate(e, hospitalMap, ambulanceMap);
    }

    private Emergency hydrate(
            Emergency e,
            Map<Integer, Map<String, Object>> hospitalMap,
            Map<Integer, Map<String, Object>> ambulanceMap) {
        if (e.getCreatedById() != null) e.setCreatedBy(hospitalMap.get(e.getCreatedById()));
        if (e.getAcceptedById() != null) e.setAcceptedBy(hospitalMap.get(e.getAcceptedById()));
        if (e.getAmbulanceId() != null) e.setAmbulance(ambulanceMap.get(e.getAmbulanceId()));
        return e;
    }
}
