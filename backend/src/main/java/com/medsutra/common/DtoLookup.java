package com.medsutra.common;

import com.medsutra.ambulance.Ambulance;
import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.patient.Patient;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class DtoLookup {
    private DtoLookup() {}

    public static Map<Integer, Map<String, Object>> hospitalSummaries(HospitalRepository repo) {
        return repo.findAll().stream()
                .collect(Collectors.toMap(Hospital::getId, DtoLookup::hospitalSummary, (a, b) -> a));
    }

    public static Map<String, Object> hospitalSummary(Hospital h) {
        if (h == null) return null;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", h.getId());
        map.put("name", h.getName());
        map.put("phone", h.getPhone());
        map.put("email", h.getEmail());
        map.put("address", h.getAddress() == null ? "" : h.getAddress());
        map.put("lat", h.getLat());
        map.put("lng", h.getLng());
        return map;
    }

    public static Map<String, Object> patientSummary(Patient p) {
        if (p == null) return null;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId());
        map.put("name", p.getName());
        map.put("age", p.getAge());
        map.put("gender", p.getGender());
        map.put("bloodGroup", p.getBloodGroup());
        map.put("condition", p.getCondition());
        map.put("phone", p.getPhone());
        return map;
    }

    public static Map<String, Object> ambulanceSummary(Ambulance a) {
        if (a == null) return null;
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", a.getId());
        map.put("hospitalId", a.getHospitalId());
        map.put("registrationNumber", a.getRegistrationNumber());
        map.put("type", a.getType());
        map.put("driverName", a.getDriverName());
        map.put("driverPhone", a.getDriverPhone());
        map.put("status", a.getStatus());
        map.put("currentLat", a.getCurrentLat());
        map.put("currentLng", a.getCurrentLng());
        map.put("emergencyId", a.getEmergencyId());
        map.put("dispatchedAt", a.getDispatchedAt());
        map.put("enRouteAt", a.getEnRouteAt());
        map.put("arrivedAt", a.getArrivedAt());
        map.put("patientPickedUpAt", a.getPatientPickedUpAt());
        map.put("hospitalArrivedAt", a.getHospitalArrivedAt());
        return map;
    }
}
