package com.medsutra.ambulance;

import com.medsutra.common.AuthUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/ambulances")
public class AmbulanceController {
    private final AmbulanceRepository ambulances;
    private final AuthUtil auth;
    private final AmbulanceService service;

    public AmbulanceController(AmbulanceRepository ambulances, AuthUtil auth, AmbulanceService service) {
        this.ambulances = ambulances;
        this.auth = auth;
        this.service = service;
    }

    public record CreateAmbulanceRequest(
            @NotBlank String registrationNumber,
            String type,
            @NotBlank String driverName,
            String driverPhone,
            Double currentLat,
            Double currentLng) {}

    public record DispatchRequest(@NotNull Integer emergencyId) {}
    public record AutoDispatchRequest(@NotNull Integer emergencyId, String preferredType) {}
    public record StatusRequest(@NotBlank String status) {}
    public record LocationRequest(@NotNull Double currentLat, @NotNull Double currentLng) {}

    @GetMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
    public List<Ambulance> all(Authentication x) {
        return ambulances.findByHospitalIdOrderByIdAsc(auth.hospitalId(x));
    }

    @GetMapping("/available")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
    public List<Ambulance> available(Authentication x) {
        return ambulances.findByHospitalIdAndStatusOrderByIdAsc(auth.hospitalId(x), "AVAILABLE");
    }

    @GetMapping("/{id}/tracking")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance tracking(Authentication x, @PathVariable Integer id) {
        return ambulances.findByIdAndHospitalId(id, auth.hospitalId(x))
                .orElseThrow(() -> new NoSuchElementException("Ambulance not found"));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance create(Authentication x, @RequestBody @Valid CreateAmbulanceRequest req) {
        Ambulance m = new Ambulance();
        m.setHospitalId(auth.hospitalId(x));
        m.setRegistrationNumber(req.registrationNumber().trim().toUpperCase(Locale.ROOT));
        m.setType(req.type() == null || req.type().isBlank() ? "BLS" : req.type().trim().toUpperCase(Locale.ROOT));
        m.setDriverName(req.driverName().trim());
        m.setDriverPhone(req.driverPhone());
        m.setCurrentLat(req.currentLat());
        m.setCurrentLng(req.currentLng());
        m.setStatus("AVAILABLE");
        m.setEmergencyId(null);
        return ambulances.save(m);
    }

    @PostMapping("/{id}/dispatch")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance dispatch(Authentication x, @PathVariable Integer id, @RequestBody @Valid DispatchRequest request) {
        return service.dispatch(auth.hospitalId(x), id, request.emergencyId());
    }

    @PostMapping("/auto-dispatch")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance autoDispatch(Authentication x, @RequestBody @Valid AutoDispatchRequest request) {
        return service.autoDispatch(auth.hospitalId(x), request.emergencyId(), request.preferredType());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance status(Authentication x, @PathVariable Integer id, @RequestBody @Valid StatusRequest request) {
        return service.transition(auth.hospitalId(x), id, request.status());
    }

    @PatchMapping("/{id}/location")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance location(Authentication x, @PathVariable Integer id, @RequestBody @Valid LocationRequest request) {
        return service.updateLocation(auth.hospitalId(x), id, request.currentLat(), request.currentLng());
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','NURSE','EMERGENCY_COORDINATOR')")
    public Ambulance update(Authentication x, @PathVariable Integer id, @RequestBody Map<String, Object> in) {
        Ambulance m = ambulances.findByIdAndHospitalId(id, auth.hospitalId(x))
                .orElseThrow(() -> new NoSuchElementException("Ambulance not found"));
        if (in.get("registrationNumber") != null) m.setRegistrationNumber(String.valueOf(in.get("registrationNumber")).trim());
        if (in.get("type") != null) m.setType(String.valueOf(in.get("type")).trim().toUpperCase(Locale.ROOT));
        if (in.get("driverName") != null) m.setDriverName(String.valueOf(in.get("driverName")).trim());
        if (in.get("driverPhone") != null) m.setDriverPhone(String.valueOf(in.get("driverPhone")).trim());
        if (in.get("currentLat") instanceof Number lat) m.setCurrentLat(lat.doubleValue());
        if (in.get("currentLng") instanceof Number lng) m.setCurrentLng(lng.doubleValue());
        return ambulances.save(m);
    }
}
