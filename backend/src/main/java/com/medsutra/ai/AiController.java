package com.medsutra.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medsutra.common.AuthUtil;
import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import com.medsutra.resource.Resource;
import com.medsutra.resource.ResourceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/ai")
public class AiController {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String triageUrl;
    private final String base;
    private final HospitalRepository hospitals;
    private final ResourceRepository resources;
    private final PatientRepository patients;
    private final AuthUtil auth;
    private final ObjectMapper mapper;

    public AiController(
            @Value("${app.ai.triage-url}") String t,
            @Value("${app.ai.base-url}") String b,
            HospitalRepository hospitals,
            ResourceRepository resources,
            PatientRepository patients,
            AuthUtil auth,
            ObjectMapper mapper) {
        this.triageUrl = t;
        this.base = b;
        this.hospitals = hospitals;
        this.resources = resources;
        this.patients = patients;
        this.auth = auth;
        this.mapper = mapper;
    }

    @PostMapping("/triage")
    public ResponseEntity<String> triage(@RequestBody String body, Authentication authCtx) {
        return proxy(triageUrl, enrichWithAuthContext(body, authCtx, true));
    }

    @PostMapping("/chat")
    public ResponseEntity<String> chat(@RequestBody String body, Authentication authCtx) {
        return proxy(base + "/ai/chat", enrichWithAuthContext(body, authCtx, false));
    }

    @PostMapping("/control-dashboard")
    public List<Map<String, Object>> control(@RequestBody Map<String, Object> b) {
        int n = Math.max(0, ((Number) b.getOrDefault("patientCount", 0)).intValue());
        List<Hospital> ranked = hospitals.findAll().stream()
                .sorted(Comparator.comparingInt(this::capacityScore).reversed())
                .toList();

        List<Integer> ids = ranked.isEmpty()
                ? List.of(1)
                : ranked.stream().map(Hospital::getId).toList();

        List<Map<String, Object>> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            out.add(Map.of(
                    "ambulanceId", i + 1,
                    "hospitalId", ids.get(i % ids.size())
            ));
        }
        return out;
    }

    private String enrichWithAuthContext(String body, Authentication authCtx, boolean includePatientDetails) {
        if (authCtx == null || !authCtx.isAuthenticated()) {
            return body;
        }
        try {
            Map<String, Object> payload = mapper.readValue(body, new TypeReference<>() {});
            String role = auth.role(authCtx);
            Integer jwtHospitalId = auth.hospitalId(authCtx);

            if (!includePatientDetails && (payload.get("hospitalId") == null || String.valueOf(payload.get("hospitalId")).isBlank())) {
                payload.put("hospitalId", String.valueOf(jwtHospitalId));
            }

            Patient matchedPatient = null;
            if ("PATIENT".equals(role)) {
                Integer pid = auth.patientId(authCtx);
                payload.putIfAbsent("patientId", pid);
                matchedPatient = patients.findById(pid).orElse(null);
            } else if (payload.get("patientId") instanceof Number numId) {
                matchedPatient = patients.findByIdAndHospitalId(numId.intValue(), jwtHospitalId).orElse(null);
            }

            if (matchedPatient != null && includePatientDetails) {
                if (isBlank(payload.get("patientName")) && matchedPatient.getName() != null) {
                    payload.put("patientName", matchedPatient.getName());
                }
                if (payload.get("patientAge") == null && matchedPatient.getAge() != null) {
                    payload.put("patientAge", matchedPatient.getAge());
                }
                if (isBlank(payload.get("patientGender")) && matchedPatient.getGender() != null) {
                    payload.put("patientGender", matchedPatient.getGender());
                }
                if (isBlank(payload.get("bloodGroup")) && matchedPatient.getBloodGroup() != null) {
                    payload.put("bloodGroup", matchedPatient.getBloodGroup());
                }
                if (isBlank(payload.get("allergies")) && matchedPatient.getAllergies() != null) {
                    payload.put("allergies", matchedPatient.getAllergies());
                }
                if (isBlank(payload.get("medicalHistory")) && matchedPatient.getMedicalHistory() != null) {
                    payload.put("medicalHistory", matchedPatient.getMedicalHistory());
                }
                if (isBlank(payload.get("existingConditions")) && matchedPatient.getCondition() != null) {
                    payload.put("existingConditions", matchedPatient.getCondition());
                }
            }
            return mapper.writeValueAsString(payload);
        } catch (Exception ignored) {
            return body;
        }
    }

    private static boolean isBlank(Object value) {
        return value == null || String.valueOf(value).trim().isEmpty();
    }

    private int capacityScore(Hospital h) {
        int score = 0;
        for (Resource r : resources.findByHospitalId(h.getId())) {
            int units = r.getUnits() == null ? 0 : r.getUnits();
            score += switch (String.valueOf(r.getName())) {
                case "ICU_BED" -> units * 3;
                case "VENTILATOR" -> units * 2;
                case "GENERAL_BED", "AMBULANCE" -> units;
                default -> 0;
            };
        }
        return score;
    }

    private ResponseEntity<String> proxy(String url, String body) {
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> x = HTTP.send(r, HttpResponse.BodyHandlers.ofString());
            return ResponseEntity
                    .status(x.statusCode())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(x.body());
        } catch (Exception ex) {
            return ResponseEntity
                    .status(502)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"AI service is temporarily unavailable\"}");
        }
    }
}
