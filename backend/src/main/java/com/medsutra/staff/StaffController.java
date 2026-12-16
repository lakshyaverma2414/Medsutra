package com.medsutra.staff;

import org.springframework.security.core.Authentication;
import com.medsutra.audit.AuditLog;
import com.medsutra.audit.AuditLogRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/staff")
public class StaffController {

    private static final Set<String> ROLES = Set.of(
            "DOCTOR",
            "NURSE",
            "RECEPTIONIST",
            "LAB_TECHNICIAN",
            "PHARMACIST",
            "BILLING_STAFF",
            "EMERGENCY_COORDINATOR",
            "BLOOD_BANK_STAFF"
    );

    private final StaffRepository repo;
    private final PasswordEncoder encoder;
    private final AuditLogRepository audits;

    public StaffController(
            StaffRepository repo,
            PasswordEncoder encoder,
            AuditLogRepository audits
    ) {
        this.repo = repo;
        this.encoder = encoder;
        this.audits = audits;
    }

    record Create(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6) String password,
            @NotBlank String role,
            String phone,
            String department
    ) {}

    record Update(
            String name,
            String phone,
            String department,
            String role,
            Boolean active
    ) {}

    private Integer hospitalId(Authentication a) {
        return (Integer) a.getPrincipal();
    }

    private Map<String, Object> view(Staff s) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("id", s.getId());
        result.put("hospitalId", s.getHospitalId());
        result.put("name", s.getName());
        result.put("email", s.getEmail());
        result.put("phone", s.getPhone() == null ? "" : s.getPhone());
        result.put(
                "department",
                s.getDepartment() == null ? "" : s.getDepartment()
        );
        result.put("role", s.getRole());
        result.put("active", s.isActive());
        result.put("createdAt", s.getCreatedAt());

        return result;
    }

    @GetMapping
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public List<Map<String, Object>> list(Authentication a) {

        return repo
                .findByHospitalIdOrderByNameAsc(hospitalId(a))
                .stream()
                .map(this::view)
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ResponseEntity<?> create(
            Authentication a,
            @RequestBody @Valid Create x
    ) {

        Integer h = hospitalId(a);

        if (repo.findByEmail(x.email()).isPresent()) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of("message", "Email already exists"));
        }

        String role = x.role().toUpperCase(Locale.ROOT);

        if (!ROLES.contains(role)) {
            return ResponseEntity
                    .badRequest()
                    .body(Map.of("message", "Invalid staff role"));
        }

        Staff s = new Staff();

        s.setHospitalId(h);
        s.setName(x.name());
        s.setEmail(x.email());
        s.setPhone(x.phone());
        s.setDepartment(x.department());
        s.setRole(role);
        s.setPassword(encoder.encode(x.password()));

        s = repo.save(s);

        audit(
                h,
                "STAFF_CREATED",
                "Staff",
                s.getId().toString(),
                role
        );

        return ResponseEntity.ok(view(s));
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ResponseEntity<?> update(
            Authentication a,
            @PathVariable Integer id,
            @RequestBody Update x
    ) {

        Integer h = hospitalId(a);

        Staff s = repo
                .findByIdAndHospitalId(id, h)
                .orElseThrow(
                        () -> new IllegalArgumentException(
                                "Staff member not found"
                        )
                );

        if (x.role() != null) {

            String role = x.role().toUpperCase(Locale.ROOT);

            if (!ROLES.contains(role)) {
                return ResponseEntity
                        .badRequest()
                        .body(Map.of("message", "Invalid staff role"));
            }

            s.setRole(role);
        }

        if (x.name() != null) {
            s.setName(x.name());
        }

        if (x.phone() != null) {
            s.setPhone(x.phone());
        }

        if (x.department() != null) {
            s.setDepartment(x.department());
        }

        if (x.active() != null) {
            s.setActive(x.active());
        }

        s = repo.save(s);

        audit(
                h,
                "STAFF_UPDATED",
                "Staff",
                id.toString(),
                "role=" + s.getRole() + ",active=" + s.isActive()
        );

        return ResponseEntity.ok(view(s));
    }

    @GetMapping("/roles")
    public Map<String, Object> roles() {

        Map<String, List<String>> permissions =
                new LinkedHashMap<>();

        permissions.put(
                "HOSPITAL_ADMIN",
                List.of("ALL")
        );

        permissions.put(
                "DOCTOR",
                List.of(
                        "PATIENTS",
                        "APPOINTMENTS",
                        "CLINICAL",
                        "LAB_READ",
                        "PRESCRIPTIONS",
                        "EMERGENCIES"
                )
        );

        permissions.put(
                "NURSE",
                List.of(
                        "PATIENTS",
                        "ADMISSIONS",
                        "WARD",
                        "EMERGENCIES"
                )
        );

        permissions.put(
                "RECEPTIONIST",
                List.of(
                        "PATIENTS",
                        "APPOINTMENTS",
                        "ADMISSIONS"
                )
        );

        permissions.put(
                "LAB_TECHNICIAN",
                List.of("LAB")
        );

        permissions.put(
                "PHARMACIST",
                List.of("PHARMACY")
        );

        permissions.put(
                "BILLING_STAFF",
                List.of("BILLING")
        );

        permissions.put(
                "EMERGENCY_COORDINATOR",
                List.of(
                        "EMERGENCIES",
                        "AMBULANCE",
                        "TRANSFERS"
                )
        );

        permissions.put(
                "BLOOD_BANK_STAFF",
                List.of(
                        "BLOOD_BANK",
                        "BLOOD_REQUESTS"
                )
        );

        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put(
                "roles",
                ROLES.stream().sorted().toList()
        );

        response.put(
                "permissions",
                permissions
        );

        return response;
    }

    private void audit(
            Integer h,
            String action,
            String type,
            String id,
            String details
    ) {

        AuditLog l = new AuditLog();

        l.setHospitalId(h);
        l.setAction(action);
        l.setEntityType(type);
        l.setEntityId(id);
        l.setDetails(details);

        audits.save(l);
    }
}