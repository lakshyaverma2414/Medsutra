package com.medsutra.resource;

import com.medsutra.bloodbank.BloodBankService;
import com.medsutra.common.AuthUtil;
import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.notification.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/blood-stock")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','EMERGENCY_COORDINATOR','BLOOD_BANK_STAFF')")
public class BloodStockController {
    private static final List<String> STANDARD_GROUPS = List.of(
            "A_POSITIVE", "A_NEGATIVE", "B_POSITIVE", "B_NEGATIVE",
            "AB_POSITIVE", "AB_NEGATIVE", "O_POSITIVE", "O_NEGATIVE"
    );

    private final BloodStockRepository stock;
    private final HospitalRepository hospitals;
    private final AuthUtil auth;
    private final NotificationService notifications;
    private final BloodBankService bloodBank;

    public BloodStockController(
            BloodStockRepository stock,
            HospitalRepository hospitals,
            AuthUtil auth,
            NotificationService notifications,
            BloodBankService bloodBank) {
        this.stock = stock;
        this.hospitals = hospitals;
        this.auth = auth;
        this.notifications = notifications;
        this.bloodBank = bloodBank;
    }

    public record Update(@NotBlank String bloodGroup, @NotNull @Min(0) Integer units) {}
    public record Adjust(@NotBlank String bloodGroup, @NotNull Integer delta) {}

    @GetMapping
    public List<BloodStock> all(Authentication x) {
        Map<String, BloodStock> merged = new LinkedHashMap<>();
        for (String g : STANDARD_GROUPS) merged.put(g, null);
        for (BloodStock row : stock.findByHospitalId(auth.hospitalId(x))) {
            String key = normalizeGroup(row.getBloodGroup());
            if (key == null) continue;
            BloodStock existing = merged.get(key);
            if (existing == null) {
                BloodStock copy = new BloodStock();
                copy.setId(row.getId());
                copy.setHospitalId(row.getHospitalId());
                copy.setBloodGroup(key);
                copy.setUnits(row.getUnits() == null ? 0 : row.getUnits());
                merged.put(key, copy);
            } else {
                existing.setUnits((existing.getUnits() == null ? 0 : existing.getUnits()) + (row.getUnits() == null ? 0 : row.getUnits()));
            }
        }
        return merged.values().stream().filter(Objects::nonNull).toList();
    }

    @PatchMapping
    @Transactional
    public BloodStock update(Authentication x, @RequestBody @Valid Update u) {
        Integer hospitalId = auth.hospitalId(x);
        BloodStock b = findStockRow(hospitalId, u.bloodGroup());
        int nextUnits = Math.max(0, u.units());
        b.setUnits(nextUnits);
        BloodStock saved = stock.save(b);
        bloodBank.reconcileStockToBatches(hospitalId, saved.getBloodGroup(), nextUnits);
        warnIfLow(hospitalId, saved);
        return saved;
    }

    @PatchMapping("/adjust")
    @Transactional
    public BloodStock adjust(Authentication x, @RequestBody @Valid Adjust adj) {
        Integer hospitalId = auth.hospitalId(x);
        BloodStock b = findStockRow(hospitalId, adj.bloodGroup());
        int nextUnits = (b.getUnits() == null ? 0 : b.getUnits()) + adj.delta();
        if (nextUnits < 0) {
            throw new IllegalArgumentException("Insufficient " + b.getBloodGroup() + " blood units available");
        }
        b.setUnits(nextUnits);
        BloodStock saved = stock.save(b);
        bloodBank.reconcileStockToBatches(hospitalId, saved.getBloodGroup(), nextUnits);
        warnIfLow(hospitalId, saved);
        return saved;
    }

    @GetMapping("/network")
    public List<Map<String, Object>> network() {
        Map<Integer, Hospital> hospitalById = hospitals.findAll().stream()
                .collect(Collectors.toMap(Hospital::getId, h -> h, (a, b) -> a));

        Map<String, Map<Integer, Map<String, Object>>> hospitalsByGroup = new LinkedHashMap<>();
        Map<String, Integer> totalsByGroup = new LinkedHashMap<>();
        for (String g : STANDARD_GROUPS) {
            hospitalsByGroup.put(g, new LinkedHashMap<>());
            totalsByGroup.put(g, 0);
        }

        for (BloodStock row : stock.findAll()) {
            String normalized = normalizeGroup(row.getBloodGroup());
            if (normalized == null) continue;
            int units = row.getUnits() == null ? 0 : row.getUnits();
            totalsByGroup.merge(normalized, units, Integer::sum);
            Hospital h = hospitalById.get(row.getHospitalId());
            if (h != null) {
                Map<Integer, Map<String, Object>> groupMap = hospitalsByGroup.computeIfAbsent(normalized, k -> new LinkedHashMap<>());
                Map<String, Object> existing = groupMap.get(h.getId());
                if (existing == null) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("id", h.getId());
                    entry.put("name", h.getName());
                    entry.put("phone", h.getPhone());
                    entry.put("address", h.getAddress() == null ? "" : h.getAddress());
                    entry.put("units", units);
                    groupMap.put(h.getId(), entry);
                } else {
                    existing.put("units", ((Number) existing.get("units")).intValue() + units);
                }
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (String g : totalsByGroup.keySet()) {
            List<Map<String, Object>> donors = new ArrayList<>(hospitalsByGroup.getOrDefault(g, Map.of()).values());
            donors.sort(Comparator.<Map<String, Object>>comparingInt(m -> ((Number) m.getOrDefault("units", 0)).intValue())
                    .reversed()
                    .thenComparing(m -> String.valueOf(m.getOrDefault("name", ""))));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("bloodGroup", formatLabel(g));
            item.put("bloodGroupEnum", g);
            item.put("units", totalsByGroup.getOrDefault(g, 0));
            item.put("fromHospital", donors);
            out.add(item);
        }
        return out;
    }

    private BloodStock findStockRow(Integer hospitalId, String rawGroup) {
        String normalized = normalizeGroup(rawGroup);
        String legacy = normalized == null ? null : normalized.replace("_POSITIVE", "_PLUS").replace("_NEGATIVE", "_MINUS");
        return stock.findByHospitalIdAndBloodGroup(hospitalId, normalized)
                .or(() -> legacy == null ? Optional.empty() : stock.findByHospitalIdAndBloodGroup(hospitalId, legacy))
                .or(() -> stock.findByHospitalIdAndBloodGroup(hospitalId, rawGroup.trim().toUpperCase(Locale.ROOT)))
                .orElseThrow(() -> new NoSuchElementException("Blood group not found"));
    }

    private String normalizeGroup(String g) {
        if (g == null) return null;
        return switch (g.trim().toUpperCase(Locale.ROOT)) {
            case "A+", "A_PLUS", "A_POSITIVE" -> "A_POSITIVE";
            case "A-", "A_MINUS", "A_NEGATIVE" -> "A_NEGATIVE";
            case "B+", "B_PLUS", "B_POSITIVE" -> "B_POSITIVE";
            case "B-", "B_MINUS", "B_NEGATIVE" -> "B_NEGATIVE";
            case "AB+", "AB_PLUS", "AB_POSITIVE" -> "AB_POSITIVE";
            case "AB-", "AB_MINUS", "AB_NEGATIVE" -> "AB_NEGATIVE";
            case "O+", "O_PLUS", "O_POSITIVE" -> "O_POSITIVE";
            case "O-", "O_MINUS", "O_NEGATIVE" -> "O_NEGATIVE";
            default -> g.trim().toUpperCase(Locale.ROOT);
        };
    }

    private String formatLabel(String g) {
        return g.replace("_POSITIVE", "+").replace("_PLUS", "+")
                .replace("_NEGATIVE", "-").replace("_MINUS", "-");
    }

    private void warnIfLow(Integer hospitalId, BloodStock b) {
        if (b.getUnits() != null && b.getUnits() <= 2) {
            notifications.critical(
                    hospitalId,
                    null,
                    "HOSPITAL_ADMIN",
                    "LOW_BLOOD_STOCK",
                    "Low blood stock: " + b.getBloodGroup(),
                    "Blood group " + b.getBloodGroup() + " is down to " + b.getUnits() + " unit(s)."
            );
        }
    }
}
