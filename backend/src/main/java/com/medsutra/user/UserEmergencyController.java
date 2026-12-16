package com.medsutra.user;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medsutra.ambulance.Ambulance;
import com.medsutra.ambulance.AmbulanceRepository;
import com.medsutra.ambulance.AmbulanceService;
import com.medsutra.common.AuthUtil;
import com.medsutra.common.DtoLookup;
import com.medsutra.emergency.HospitalUserEmergency;
import com.medsutra.emergency.HospitalUserEmergencyRepository;
import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.notification.NotificationService;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/user/emergency")
public class UserEmergencyController {
    private static final Set<String> VALID_STATUSES = Set.of(
            "hospital_notified",
            "ambulance_dispatched",
            "ambulance_arriving",
            "patient_picked",
            "completed"
    );
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final HospitalUserEmergencyRepository emergencies;
    private final HospitalRepository hospitals;
    private final AmbulanceRepository ambulances;
    private final AmbulanceService ambulanceService;
    private final NotificationService notifications;
    private final PatientRepository patients;
    private final AuthUtil auth;
    private final ObjectMapper mapper;
    private final String triageUrl;

    public UserEmergencyController(
            HospitalUserEmergencyRepository emergencies,
            HospitalRepository hospitals,
            AmbulanceRepository ambulances,
            AmbulanceService ambulanceService,
            NotificationService notifications,
            PatientRepository patients,
            AuthUtil auth,
            ObjectMapper mapper,
            @Value("${app.ai.triage-url}") String triageUrl) {
        this.emergencies = emergencies;
        this.hospitals = hospitals;
        this.ambulances = ambulances;
        this.ambulanceService = ambulanceService;
        this.notifications = notifications;
        this.patients = patients;
        this.auth = auth;
        this.mapper = mapper;
        this.triageUrl = triageUrl;
    }

    @PostMapping
    @Transactional
    public Map<String, Object> create(@RequestBody HospitalUserEmergency e, Authentication authCtx) {
        if (e.getEmergencyType() == null || e.getEmergencyType().isBlank()) {
            throw new IllegalArgumentException("emergencyType is required");
        }
        if (e.getUserLat() != null && (e.getUserLat() < -90 || e.getUserLat() > 90)) {
            throw new IllegalArgumentException("Invalid userLat");
        }
        if (e.getUserLng() != null && (e.getUserLng() < -180 || e.getUserLng() > 180)) {
            throw new IllegalArgumentException("Invalid userLng");
        }

        e.setId(null);
        e.setEmergencyType(e.getEmergencyType().trim());
        e.setActive(true);
        e.setEmergencyStatus("hospital_notified");

        enrichFromAuthenticatedPatient(e, authCtx);
        Map<String, Object> triage = invokeAiTriage(e);
        if (triage != null) {
            if (triage.get("severity") != null) {
                e.setSeverity(String.valueOf(triage.get("severity")));
            }
            if (triage.get("specialization") != null) {
                e.setRecommendedSpecialization(String.valueOf(triage.get("specialization")));
            }
            if (triage.get("summary") != null) {
                e.setTriageSummary(String.valueOf(triage.get("summary")));
            }
        }

        Hospital targetHospital = resolveTargetHospital(e, triage);
        if (targetHospital != null) {
            e.setHospitalId(targetHospital.getId());
            e.setHospitalName(targetHospital.getName());
            e.setHospitalPhone(targetHospital.getPhone());
            e.setHospitalEmail(targetHospital.getEmail());
            e.setHospitalAddress(targetHospital.getAddress());
            e.setHospitalLat(targetHospital.getLat());
            e.setHospitalLng(targetHospital.getLng());
        }

        HospitalUserEmergency saved = emergencies.save(e);
        Ambulance allotted = ambulanceService.allotForUserEmergency(saved);
        if (allotted != null) {
            saved.setEmergencyStatus("ambulance_dispatched");
            saved = emergencies.save(saved);
        }

        if (saved.getHospitalId() != null) {
            String triageLabel = saved.getSeverity() != null
                    ? " [" + saved.getSeverity().toUpperCase(Locale.ROOT)
                            + (saved.getRecommendedSpecialization() != null ? " / " + saved.getRecommendedSpecialization() : "")
                            + "]"
                    : "";
            notifications.critical(
                    saved.getHospitalId(),
                    null,
                    "EMERGENCY_COORDINATOR",
                    "USER_EMERGENCY",
                    "Incoming public emergency",
                    "Public SOS #" + saved.getId() + " (" + saved.getEmergencyType() + ")" + triageLabel
                            + (allotted != null ? " — Ambulance " + allotted.getRegistrationNumber() + " allotted." : " — awaiting ambulance.")
            );
        }

        Map<String, Object> payload = toEmergencyPayload(saved, allotted, triage);
        Map<String, Object> response = new LinkedHashMap<>(payload);
        response.put("emergency", payload);
        return response;
    }

    @GetMapping("/{id}/status")
    public Map<String, Object> status(@PathVariable Integer id) {
        HospitalUserEmergency e = emergencies.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency request not found"));
        Ambulance a = e.getAmbulanceId() == null ? null : ambulances.findById(e.getAmbulanceId()).orElse(null);
        Map<String, Object> payload = toEmergencyPayload(e, a, null);
        Map<String, Object> out = new LinkedHashMap<>(payload);
        out.put("status", e.getEmergencyStatus());
        out.put("emergency", payload);
        return out;
    }

    @PostMapping("/status")
    @Transactional
    public Map<String, Object> update(@RequestBody Map<String, Object> b) {
        Object rawId = b.get("id") != null ? b.get("id") : b.get("emergencyId");
        Integer id = null;
        if (rawId instanceof Number numId) {
            id = numId.intValue();
        } else if (rawId != null) {
            try {
                id = Integer.valueOf(String.valueOf(rawId).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        if (id == null) {
            throw new IllegalArgumentException("Valid id or emergencyId is required");
        }

        HospitalUserEmergency e = emergencies.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency request not found"));

        String nextStatus = null;
        if (b.get("status") != null) {
            nextStatus = String.valueOf(b.get("status")).trim().toLowerCase(Locale.ROOT);
            if (!VALID_STATUSES.contains(nextStatus)) {
                throw new IllegalArgumentException("Invalid emergency status: " + nextStatus);
            }
            e.setEmergencyStatus(nextStatus);
            if (b.get("active") == null && "completed".equals(nextStatus)) {
                e.setActive(false);
            }
        }
        if (b.get("active") instanceof Boolean active) {
            e.setActive(active);
        }
        Object actorType = b.get("lastUpdatedByType") != null ? b.get("lastUpdatedByType") : b.get("actorType");
        Object actorId = b.get("lastUpdatedById") != null ? b.get("lastUpdatedById") : b.get("actorId");
        if (actorType != null) {
            e.setLastUpdatedByType(String.valueOf(actorType));
        }
        if (actorId != null) {
            e.setLastUpdatedById(String.valueOf(actorId));
        }

        Ambulance synced = nextStatus != null ? ambulanceService.syncForUserEmergencyStatus(e, nextStatus) : null;
        HospitalUserEmergency saved = emergencies.save(e);
        if (synced == null && saved.getAmbulanceId() != null) {
            synced = ambulances.findById(saved.getAmbulanceId()).orElse(null);
        }

        Map<String, Object> payload = toEmergencyPayload(saved, synced, null);
        Map<String, Object> out = new LinkedHashMap<>(payload);
        out.put("emergency", payload);
        return out;
    }

    private void enrichFromAuthenticatedPatient(HospitalUserEmergency e, Authentication authCtx) {
        if (authCtx == null || !authCtx.isAuthenticated() || !"PATIENT".equals(auth.role(authCtx))) {
            return;
        }
        try {
            Patient p = patients.findById(auth.patientId(authCtx)).orElse(null);
            if (p == null) {
                return;
            }
            if (isBlank(e.getPatientName()) && p.getName() != null) e.setPatientName(p.getName());
            if (e.getPatientAge() == null && p.getAge() != null) e.setPatientAge(p.getAge());
            if (isBlank(e.getPatientGender()) && p.getGender() != null) e.setPatientGender(p.getGender());
            if (isBlank(e.getBloodGroup()) && p.getBloodGroup() != null) e.setBloodGroup(p.getBloodGroup());
            if (isBlank(e.getAllergies()) && p.getAllergies() != null) e.setAllergies(p.getAllergies());
            if (isBlank(e.getMedicalHistory()) && p.getMedicalHistory() != null) e.setMedicalHistory(p.getMedicalHistory());
        } catch (Exception ignored) {
        }
    }

    private Map<String, Object> invokeAiTriage(HospitalUserEmergency e) {
        if (e.getUserLat() == null || e.getUserLng() == null) {
            return null;
        }
        try {
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("emergencyType", e.getEmergencyType());
            req.put("description", e.getDescription() != null && e.getDescription().length() >= 3 ? e.getDescription() : e.getEmergencyType());
            req.put("patientAge", e.getPatientAge() != null ? e.getPatientAge() : 35);
            req.put("userLat", e.getUserLat());
            req.put("userLng", e.getUserLng());
            if (!isBlank(e.getPatientName())) req.put("patientName", e.getPatientName());
            if (!isBlank(e.getPatientGender())) req.put("patientGender", e.getPatientGender());
            if (!isBlank(e.getBloodGroup())) req.put("bloodGroup", e.getBloodGroup());
            if (!isBlank(e.getAllergies())) req.put("allergies", e.getAllergies());
            if (!isBlank(e.getMedicalHistory())) req.put("medicalHistory", e.getMedicalHistory());
            if (!isBlank(e.getConsciousness())) req.put("consciousness", e.getConsciousness());
            if (!isBlank(e.getBreathingStatus())) req.put("breathingStatus", e.getBreathingStatus());

            HttpRequest httpReq = HttpRequest.newBuilder(URI.create(triageUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(req)))
                    .build();
            HttpResponse<String> resp = HTTP.send(httpReq, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return mapper.readValue(resp.body(), new TypeReference<>() {});
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Hospital resolveTargetHospital(HospitalUserEmergency e, Map<String, Object> triage) {
        if (e.getHospitalId() != null) {
            return hospitals.findById(e.getHospitalId()).orElse(null);
        }
        if (triage != null) {
            Object candidate = triage.get("stabilizationHospital") != null
                    ? triage.get("stabilizationHospital")
                    : triage.get("recommendedHospital");
            if (candidate instanceof Map<?, ?> rec && rec.get("id") instanceof Number recId) {
                Hospital aiPicked = hospitals.findById(recId.intValue()).orElse(null);
                if (aiPicked != null) {
                    boolean hasAmb = !ambulances.findByHospitalIdAndStatusOrderByIdAsc(aiPicked.getId(), "AVAILABLE").isEmpty();
                    if (hasAmb) {
                        return aiPicked;
                    }
                }
            }
        }
        if (e.getUserLat() != null && e.getUserLng() != null) {
            return findNearestHospital(e.getUserLat(), e.getUserLng());
        }
        return hospitals.findAll().stream().findFirst().orElse(null);
    }

    private Map<String, Object> toEmergencyPayload(HospitalUserEmergency e, Ambulance a, Map<String, Object> triage) {
        Map<String, Object> hospitalMap = new LinkedHashMap<>();
        hospitalMap.put("id", e.getHospitalId());
        hospitalMap.put("name", e.getHospitalName());
        hospitalMap.put("phone", e.getHospitalPhone());
        hospitalMap.put("email", e.getHospitalEmail());
        hospitalMap.put("address", e.getHospitalAddress());
        hospitalMap.put("lat", e.getHospitalLat());
        hospitalMap.put("lng", e.getHospitalLng());

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", e.getId());
        map.put("emergencyType", e.getEmergencyType());
        map.put("description", e.getDescription());
        map.put("patientAge", e.getPatientAge());
        map.put("patientName", e.getPatientName());
        map.put("patientGender", e.getPatientGender());
        map.put("bloodGroup", e.getBloodGroup());
        map.put("allergies", e.getAllergies());
        map.put("medicalHistory", e.getMedicalHistory());
        map.put("severity", e.getSeverity());
        map.put("recommendedSpecialization", e.getRecommendedSpecialization());
        map.put("triageSummary", e.getTriageSummary());
        map.put("userLat", e.getUserLat());
        map.put("userLng", e.getUserLng());
        map.put("hospitalId", e.getHospitalId());
        map.put("hospitalName", e.getHospitalName());
        map.put("hospitalPhone", e.getHospitalPhone());
        map.put("hospitalEmail", e.getHospitalEmail());
        map.put("hospitalAddress", e.getHospitalAddress());
        map.put("hospitalLat", e.getHospitalLat());
        map.put("hospitalLng", e.getHospitalLng());
        map.put("ambulanceId", e.getAmbulanceId());
        map.put("emergencyStatus", e.getEmergencyStatus());
        map.put("active", e.getActive());
        map.put("createdAt", e.getCreatedAt());
        map.put("updatedAt", e.getUpdatedAt());
        map.put("hospital", e.getHospitalId() != null ? hospitalMap : null);
        map.put("ambulance", DtoLookup.ambulanceSummary(a));
        if (triage != null) {
            map.put("triage", triage);
        } else if (e.getSeverity() != null || e.getTriageSummary() != null) {
            Map<String, Object> fallbackTriage = new LinkedHashMap<>();
            fallbackTriage.put("severity", e.getSeverity());
            fallbackTriage.put("specialization", e.getRecommendedSpecialization());
            fallbackTriage.put("summary", e.getTriageSummary());
            map.put("triage", fallbackTriage);
        }
        return map;
    }

    private Hospital findNearestHospital(double userLat, double userLng) {
        List<Hospital> withCoords = hospitals.findAll().stream()
                .filter(h -> h.getLat() != null && h.getLng() != null)
                .toList();
        if (withCoords.isEmpty()) {
            return hospitals.findAll().stream().findFirst().orElse(null);
        }
        List<Hospital> withAvailableAmbulance = withCoords.stream()
                .filter(h -> !ambulances.findByHospitalIdAndStatusOrderByIdAsc(h.getId(), "AVAILABLE").isEmpty())
                .toList();
        List<Hospital> pool = withAvailableAmbulance.isEmpty() ? withCoords : withAvailableAmbulance;
        return pool.stream()
                .min(Comparator.comparingDouble(h -> haversineKm(userLat, userLng, h.getLat(), h.getLng())))
                .orElse(null);
    }

    private double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
