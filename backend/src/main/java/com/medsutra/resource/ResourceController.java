package com.medsutra.resource;

import com.medsutra.common.AuthUtil;
import com.medsutra.notification.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/resources")
public class ResourceController {
    private final ResourceRepository resources;
    private final AuthUtil auth;
    private final NotificationService notifications;

    public ResourceController(
            ResourceRepository resources,
            AuthUtil auth,
            NotificationService notifications) {
        this.resources = resources;
        this.auth = auth;
        this.notifications = notifications;
    }

    public record Update(@NotBlank String name, @NotNull @Min(0) Integer units) {}
    public record Adjust(@NotBlank String name, @NotNull Integer delta) {}

    @GetMapping
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
    public List<Resource> all(Authentication x) {
        return resources.findByHospitalId(auth.hospitalId(x));
    }

    @PatchMapping
    @Transactional
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','EMERGENCY_COORDINATOR')")
    public Resource update(Authentication x, @RequestBody @Valid Update u) {
        Integer hospitalId = auth.hospitalId(x);
        String key = u.name().trim().toUpperCase(Locale.ROOT);
        Resource z = resources.findByHospitalIdAndName(hospitalId, key)
                .orElseThrow(() -> new NoSuchElementException("Resource not found"));
        z.setUnits(Math.max(0, u.units()));
        Resource saved = resources.save(z);
        warnIfLow(hospitalId, saved);
        return saved;
    }

    @PatchMapping("/adjust")
    @Transactional
    @PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','EMERGENCY_COORDINATOR')")
    public Resource adjust(Authentication x, @RequestBody @Valid Adjust adj) {
        Integer hospitalId = auth.hospitalId(x);
        String key = adj.name().trim().toUpperCase(Locale.ROOT);
        Resource z = resources.findByHospitalIdAndName(hospitalId, key)
                .orElseThrow(() -> new NoSuchElementException("Resource not found"));
        int nextUnits = (z.getUnits() == null ? 0 : z.getUnits()) + adj.delta();
        if (nextUnits < 0) {
            throw new IllegalArgumentException("Insufficient " + key + " units available");
        }
        z.setUnits(nextUnits);
        Resource saved = resources.save(z);
        warnIfLow(hospitalId, saved);
        return saved;
    }

    private void warnIfLow(Integer hospitalId, Resource r) {
        int units = r.getUnits() == null ? 0 : r.getUnits();
        boolean low = switch (r.getName()) {
            case "ICU_BED" -> units <= 2;
            case "VENTILATOR" -> units <= 1;
            case "OXYGEN_CYLINDER" -> units <= 5;
            case "AMBULANCE" -> units <= 0;
            default -> false;
        };
        if (low) {
            notifications.critical(
                    hospitalId,
                    null,
                    "HOSPITAL_ADMIN",
                    "LOW_RESOURCE",
                    "Low resource alert: " + r.getName(),
                    r.getName() + " has dropped to " + units + " available unit(s)."
            );
        }
    }
}
