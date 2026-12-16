package com.medsutra.ambulance;

import com.medsutra.emergency.Emergency;
import com.medsutra.emergency.EmergencyRepository;
import com.medsutra.emergency.HospitalUserEmergency;
import com.medsutra.notification.NotificationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
public class AmbulanceService {
    private final AmbulanceRepository ambulances;
    private final EmergencyRepository emergencies;
    private final NotificationService notifications;

    public AmbulanceService(
            AmbulanceRepository ambulances,
            EmergencyRepository emergencies,
            NotificationService notifications) {
        this.ambulances = ambulances;
        this.emergencies = emergencies;
        this.notifications = notifications;
    }

    @Transactional
    public Ambulance dispatch(Integer hospitalId, Integer ambulanceId, Integer emergencyId) {
        Ambulance a = ambulances.findByIdAndHospitalId(ambulanceId, hospitalId)
                .orElseThrow(() -> new NoSuchElementException("Ambulance not found"));
        if (!"AVAILABLE".equalsIgnoreCase(a.getStatus())) {
            throw new IllegalArgumentException("Ambulance is not available");
        }
        Emergency e = emergencies.findByIdAndAcceptedById(emergencyId, hospitalId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency is not accepted by this hospital"));
        if (!"ACCEPTED".equalsIgnoreCase(e.getStatus()) && !"PENDING".equalsIgnoreCase(e.getStatus())) {
            throw new IllegalArgumentException("Emergency cannot receive an ambulance in its current state");
        }
        if (ambulances.findFirstByHospitalIdAndEmergencyId(hospitalId, emergencyId)
                .filter(x -> !x.getId().equals(ambulanceId)).isPresent()) {
            throw new IllegalArgumentException("Another ambulance is already assigned to this emergency");
        }

        a.setEmergencyId(emergencyId);
        a.setStatus("DISPATCHED");
        a.setDispatchedAt(LocalDateTime.now());
        a.setEnRouteAt(null);
        a.setArrivedAt(null);
        a.setPatientPickedUpAt(null);
        a.setHospitalArrivedAt(null);

        e.setAmbulanceId(ambulanceId);
        e.setStatus("AMBULANCE_DISPATCHED");
        emergencies.save(e);

        Ambulance saved = ambulances.save(a);
        notifications.critical(
                hospitalId,
                e.getPatientId(),
                "EMERGENCY_COORDINATOR",
                "AMBULANCE_DISPATCHED",
                "Ambulance dispatched",
                "Ambulance #" + ambulanceId + " (" + a.getRegistrationNumber() + ") dispatched for emergency #" + emergencyId + "."
        );
        notifications.info(
                hospitalId,
                e.getPatientId(),
                "NURSE",
                "AMBULANCE_DISPATCHED",
                "Ambulance dispatched",
                "Ambulance #" + ambulanceId + " is on the emergency assignment."
        );
        return saved;
    }

    @Transactional
    public Ambulance autoDispatch(Integer hospitalId, Integer emergencyId, String preferredType) {
        List<Ambulance> available = ambulances.findByHospitalIdAndStatusOrderByIdAsc(hospitalId, "AVAILABLE");
        if (available.isEmpty()) {
            throw new IllegalArgumentException("No available ambulances in this hospital");
        }
        Ambulance chosen = available.getFirst();
        if (preferredType != null && !preferredType.isBlank()) {
            String target = preferredType.trim().toUpperCase(Locale.ROOT);
            chosen = available.stream()
                    .filter(a -> target.equalsIgnoreCase(a.getType()))
                    .findFirst()
                    .orElse(chosen);
        }
        return dispatch(hospitalId, chosen.getId(), emergencyId);
    }

    @Transactional
    public Ambulance allotForUserEmergency(HospitalUserEmergency ue) {
        if (ue == null || ue.getHospitalId() == null) return null;
        if (ue.getAmbulanceId() != null) {
            return ambulances.findById(ue.getAmbulanceId()).orElse(null);
        }
        List<Ambulance> available = ambulances.findByHospitalIdAndStatusOrderByIdAsc(ue.getHospitalId(), "AVAILABLE");
        if (available.isEmpty()) return null;

        String typeLower = ue.getEmergencyType() == null ? "" : ue.getEmergencyType().toLowerCase(Locale.ROOT);
        String preferred = (typeLower.contains("chest") || typeLower.contains("stroke") || typeLower.contains("unconscious") || typeLower.contains("breathing"))
                ? "ALS"
                : "BLS";
        Ambulance chosen = available.stream()
                .filter(a -> preferred.equalsIgnoreCase(a.getType()) || "ICU".equalsIgnoreCase(a.getType()))
                .findFirst()
                .orElse(available.getFirst());

        chosen.setStatus("DISPATCHED");
        chosen.setDispatchedAt(LocalDateTime.now());
        chosen.setEnRouteAt(null);
        chosen.setArrivedAt(null);
        chosen.setPatientPickedUpAt(null);
        chosen.setHospitalArrivedAt(null);
        if (chosen.getCurrentLat() == null && ue.getHospitalLat() != null) {
            chosen.setCurrentLat(ue.getHospitalLat());
        }
        if (chosen.getCurrentLng() == null && ue.getHospitalLng() != null) {
            chosen.setCurrentLng(ue.getHospitalLng());
        }
        Ambulance saved = ambulances.save(chosen);
        ue.setAmbulanceId(saved.getId());
        notifications.info(
                ue.getHospitalId(),
                null,
                "EMERGENCY_COORDINATOR",
                "AMBULANCE_ALLOTTED",
                "Ambulance allotted to public SOS",
                "Ambulance " + saved.getRegistrationNumber() + " (" + saved.getType() + ") allotted to SOS #" + ue.getId() + "."
        );
        return saved;
    }

    @Transactional
    public Ambulance syncForUserEmergencyStatus(HospitalUserEmergency ue, String nextStatus) {
        if (ue == null) return null;
        Ambulance a = ue.getAmbulanceId() != null ? ambulances.findById(ue.getAmbulanceId()).orElse(null) : null;
        if (a == null && !"completed".equals(nextStatus)) {
            a = allotForUserEmergency(ue);
        }
        if (a == null) return null;

        LocalDateTime now = LocalDateTime.now();
        switch (nextStatus) {
            case "ambulance_dispatched" -> {
                a.setStatus("DISPATCHED");
                if (a.getDispatchedAt() == null) a.setDispatchedAt(now);
            }
            case "ambulance_arriving" -> {
                a.setStatus("EN_ROUTE");
                if (a.getEnRouteAt() == null) a.setEnRouteAt(now);
            }
            case "patient_picked" -> {
                a.setStatus("PATIENT_PICKED_UP");
                if (a.getArrivedAt() == null) a.setArrivedAt(now);
                a.setPatientPickedUpAt(now);
                if (ue.getUserLat() != null && ue.getUserLng() != null) {
                    a.setCurrentLat(ue.getUserLat());
                    a.setCurrentLng(ue.getUserLng());
                }
            }
            case "completed" -> {
                a.setStatus("AVAILABLE");
                a.setHospitalArrivedAt(now);
                a.setEmergencyId(null);
                if (ue.getHospitalLat() != null && ue.getHospitalLng() != null) {
                    a.setCurrentLat(ue.getHospitalLat());
                    a.setCurrentLng(ue.getHospitalLng());
                }
            }
            default -> {
            }
        }
        return ambulances.save(a);
    }

    @Transactional
    public Ambulance updateLocation(Integer hospitalId, Integer ambulanceId, Double lat, Double lng) {
        if (lat == null || lng == null || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            throw new IllegalArgumentException("Valid latitude and longitude are required");
        }
        Ambulance a = ambulances.findByIdAndHospitalId(ambulanceId, hospitalId)
                .orElseThrow(() -> new NoSuchElementException("Ambulance not found"));
        a.setCurrentLat(lat);
        a.setCurrentLng(lng);
        return ambulances.save(a);
    }

    @Transactional
    public Ambulance transition(Integer hospitalId, Integer ambulanceId, String nextStatus) {
        Ambulance a = ambulances.findByIdAndHospitalId(ambulanceId, hospitalId)
                .orElseThrow(() -> new NoSuchElementException("Ambulance not found"));
        String current = a.getStatus() == null ? "AVAILABLE" : a.getStatus();
        String next = nextStatus == null ? "" : nextStatus.trim().toUpperCase(Locale.ROOT);
        if (!allowed(current, next)) {
            throw new IllegalArgumentException("Invalid ambulance status transition: " + current + " -> " + next);
        }

        LocalDateTime now = LocalDateTime.now();
        switch (next) {
            case "EN_ROUTE" -> a.setEnRouteAt(now);
            case "ARRIVED" -> a.setArrivedAt(now);
            case "PATIENT_PICKED_UP" -> a.setPatientPickedUpAt(now);
            case "HOSPITAL_ARRIVED" -> a.setHospitalArrivedAt(now);
            case "AVAILABLE" -> {
                a.setEmergencyId(null);
                a.setDispatchedAt(null);
                a.setEnRouteAt(null);
                a.setArrivedAt(null);
                a.setPatientPickedUpAt(null);
                a.setHospitalArrivedAt(null);
            }
            default -> {
            }
        }
        a.setStatus(next);
        Ambulance saved = ambulances.save(a);

        if ("HOSPITAL_ARRIVED".equals(next) && a.getEmergencyId() != null) {
            Emergency e = emergencies.findByIdAndAcceptedById(a.getEmergencyId(), hospitalId).orElse(null);
            if (e != null && !"ADMITTED".equalsIgnoreCase(e.getStatus()) && !"RESOLVED".equalsIgnoreCase(e.getStatus())) {
                e.setStatus("PATIENT_ARRIVED");
                emergencies.save(e);
            }
            if (e != null) {
                notifications.info(
                        hospitalId,
                        e.getPatientId(),
                        "NURSE",
                        "AMBULANCE_ARRIVED",
                        "Ambulance arrived",
                        "Ambulance #" + ambulanceId + " has arrived at the hospital."
                );
            }
        } else if (a.getEmergencyId() != null) {
            Emergency e = emergencies.findByIdAndAcceptedById(a.getEmergencyId(), hospitalId).orElse(null);
            if (e != null) {
                notifications.info(
                        hospitalId,
                        e.getPatientId(),
                        "EMERGENCY_COORDINATOR",
                        "AMBULANCE_STATUS",
                        "Ambulance status updated",
                        "Ambulance #" + ambulanceId + " status: " + next + "."
                );
            }
        }
        return saved;
    }

    private boolean allowed(String current, String next) {
        if ("AVAILABLE".equals(current)) return "DISPATCHED".equals(next);
        if ("DISPATCHED".equals(current)) return "EN_ROUTE".equals(next) || "AVAILABLE".equals(next);
        if ("EN_ROUTE".equals(current)) return "ARRIVED".equals(next);
        if ("ARRIVED".equals(current)) return "PATIENT_PICKED_UP".equals(next);
        if ("PATIENT_PICKED_UP".equals(current)) return "HOSPITAL_ARRIVED".equals(next);
        if ("HOSPITAL_ARRIVED".equals(current)) return "AVAILABLE".equals(next);
        return false;
    }
}
