package com.medsutra.bloodbank;

import com.medsutra.billing.BillingService;
import com.medsutra.emergency.Emergency;
import com.medsutra.emergency.EmergencyRepository;
import com.medsutra.notification.NotificationService;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import com.medsutra.resource.BloodStock;
import com.medsutra.resource.BloodStockRepository;
import com.medsutra.transfer.BloodNetworkTransfer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class BloodBankService {
    private static final List<String> STANDARD_GROUPS = List.of(
            "A_POSITIVE", "A_NEGATIVE", "B_POSITIVE", "B_NEGATIVE",
            "AB_POSITIVE", "AB_NEGATIVE", "O_POSITIVE", "O_NEGATIVE"
    );

    private final BloodInventoryBatchRepository batches;
    private final BloodRequestRepository requests;
    private final BloodStockRepository stock;
    private final PatientRepository patients;
    private final EmergencyRepository emergencies;
    private final NotificationService notifications;
    private final BillingService billing;

    public BloodBankService(
            BloodInventoryBatchRepository batches,
            BloodRequestRepository requests,
            BloodStockRepository stock,
            PatientRepository patients,
            EmergencyRepository emergencies,
            NotificationService notifications,
            BillingService billing) {
        this.batches = batches;
        this.requests = requests;
        this.stock = stock;
        this.patients = patients;
        this.emergencies = emergencies;
        this.notifications = notifications;
        this.billing = billing;
    }

    @Transactional
    public BloodInventoryBatch receive(Integer hospitalId, BloodInventoryBatch b) {
        b.setBloodGroup(normalizeGroup(b.getBloodGroup()));
        if (b.getBloodGroup() == null || !validGroup(b.getBloodGroup())) {
            throw new IllegalArgumentException("Invalid blood group");
        }
        if (b.getUnits() == null || b.getUnits() <= 0) {
            throw new IllegalArgumentException("Units must be positive");
        }
        if (b.getCollectionDate() == null) b.setCollectionDate(LocalDate.now());
        if (b.getExpiryDate() == null) b.setExpiryDate(b.getCollectionDate().plusDays(42));
        if (b.getExpiryDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Expiry date must be in the future");
        }
        b.setId(null);
        b.setHospitalId(hospitalId);
        b.setReservedUnits(0);
        b.setIssuedUnits(0);
        b.setStatus("AVAILABLE");
        BloodInventoryBatch saved = batches.save(b);
        syncStock(hospitalId, b.getBloodGroup());
        return saved;
    }

    @Transactional
    public BloodRequest createRequest(Integer hospitalId, BloodRequest r) {
        if (r.getPatientId() == null) throw new IllegalArgumentException("Patient is required");
        Patient p = patients.findById(r.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        if (!hospitalId.equals(p.getHospitalId())) {
            throw new IllegalArgumentException("Patient does not belong to hospital");
        }
        if (r.getUnits() == null || r.getUnits() <= 0) {
            throw new IllegalArgumentException("Units must be positive");
        }
        r.setRequestedBloodGroup(normalizeGroup(r.getRequestedBloodGroup()));
        if (r.getRequestedBloodGroup() == null || !validGroup(r.getRequestedBloodGroup())) {
            throw new IllegalArgumentException("Invalid requested blood group");
        }
        if (r.getEmergencyId() != null) {
            Emergency e = emergencies.findById(r.getEmergencyId())
                    .orElseThrow(() -> new IllegalArgumentException("Emergency not found"));
            if (!hospitalId.equals(e.getAcceptedById()) && !hospitalId.equals(e.getCreatedById())) {
                throw new IllegalArgumentException("Emergency does not belong to hospital");
            }
        }
        r.setId(null);
        r.setHospitalId(hospitalId);
        r.setStatus("REQUESTED");
        r.setReservedUnits(0);
        r.setAllocatedDonorGroup(null);
        r.setRequestedAt(LocalDateTime.now());
        BloodRequest saved = requests.save(r);
        notifications.critical(
                hospitalId, r.getPatientId(), "DOCTOR", "BLOOD_REQUEST_CREATED",
                "Blood request created",
                "Blood request #" + saved.getId() + " for " + r.getUnits() + " unit(s) of " + r.getRequestedBloodGroup() + "."
        );
        return saved;
    }

    @Transactional
    public BloodRequest reserve(Integer hospitalId, Integer id) {
        BloodRequest r = owned(hospitalId, id);
        if (!"REQUESTED".equals(r.getStatus())) {
            throw new IllegalArgumentException("Only requested blood can be reserved");
        }
        String donor = findCompatibleDonor(hospitalId, r.getRequestedBloodGroup(), r.getUnits());
        if (donor == null) throw new IllegalArgumentException("Insufficient compatible blood stock");
        int remaining = r.getUnits();
        for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(hospitalId, donor)) {
            if (expired(b) || b.available() <= 0) continue;
            int take = Math.min(remaining, b.available());
            b.setReservedUnits((b.getReservedUnits() == null ? 0 : b.getReservedUnits()) + take);
            batches.save(b);
            remaining -= take;
            if (remaining == 0) break;
        }
        r.setReservedUnits(r.getUnits());
        r.setAllocatedDonorGroup(donor);
        r.setStatus("RESERVED");
        r.setReservedAt(LocalDateTime.now());
        r.setCompatibilityNote(donor.equals(r.getRequestedBloodGroup())
                ? "Exact ABO/Rh group allocated"
                : "Compatible donor group allocated; final crossmatch required before transfusion");
        syncStock(hospitalId, donor);
        return requests.save(r);
    }

    @Transactional
    public BloodRequest issue(Integer hospitalId, Integer id) {
        BloodRequest r = owned(hospitalId, id);
        if (!"RESERVED".equals(r.getStatus())) {
            throw new IllegalArgumentException("Blood must be reserved before issue");
        }
        int remaining = r.getUnits();
        String donor = normalizeGroup(r.getAllocatedDonorGroup());
        for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(hospitalId, donor)) {
            int res = b.getReservedUnits() == null ? 0 : b.getReservedUnits();
            if (expired(b) || res <= 0) continue;
            int take = Math.min(remaining, res);
            b.setReservedUnits(res - take);
            b.setIssuedUnits((b.getIssuedUnits() == null ? 0 : b.getIssuedUnits()) + take);
            b.setStatus(b.available() == 0 ? "DEPLETED" : "AVAILABLE");
            batches.save(b);
            remaining -= take;
            if (remaining == 0) break;
        }
        if (remaining > 0) throw new IllegalArgumentException("Reserved units are no longer available");
        r.setStatus("ISSUED");
        r.setIssuedAt(LocalDateTime.now());
        r.setReservedUnits(0);
        requests.save(r);
        syncStock(hospitalId, donor);
        billing.addOtherCharge(hospitalId, r.getPatientId(), null, new BigDecimal("100"), "Blood bank / transfusion service");
        notifications.critical(
                hospitalId, r.getPatientId(), "NURSE", "BLOOD_ISSUED",
                "Blood issued",
                "Blood request #" + id + " has been issued. Verify crossmatch and transfusion protocol before administration."
        );
        return r;
    }

    @Transactional
    public BloodRequest reject(Integer hospitalId, Integer id) {
        BloodRequest r = owned(hospitalId, id);
        if (Set.of("ISSUED", "CANCELLED").contains(r.getStatus())) {
            throw new IllegalArgumentException("Request cannot be rejected");
        }
        releaseReservations(hospitalId, r);
        r.setStatus("REJECTED");
        return requests.save(r);
    }

    @Transactional
    public BloodRequest cancel(Integer hospitalId, Integer id) {
        BloodRequest r = owned(hospitalId, id);
        if ("ISSUED".equals(r.getStatus())) {
            throw new IllegalArgumentException("Issued request cannot be cancelled");
        }
        releaseReservations(hospitalId, r);
        r.setStatus("CANCELLED");
        r.setCancelledAt(LocalDateTime.now());
        return requests.save(r);
    }

    @Transactional
    public BloodNetworkTransfer completeNetworkTransfer(Integer actorHospitalId, BloodNetworkTransfer t) {
        if (!"ACCEPTED".equals(t.getStatus())) {
            throw new IllegalArgumentException("Only accepted transfers can be completed");
        }
        // Requester creates transfer with fromHospitalId = requester and toHospitalId = supplying hospital.
        if (!actorHospitalId.equals(t.getFromHospitalId())) {
            throw new IllegalArgumentException("Only requesting hospital can complete the transfer");
        }
        if (t.getToHospitalId() == null || t.getBloodGroup() == null || t.getUnits() == null || t.getUnits() <= 0) {
            throw new IllegalArgumentException("Invalid transfer details");
        }
        Integer supplierHospitalId = t.getToHospitalId();
        Integer receiverHospitalId = t.getFromHospitalId();
        String group = normalizeGroup(t.getBloodGroup());
        int remaining = t.getUnits();
        for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(supplierHospitalId, group)) {
            if (expired(b) || b.available() <= 0) continue;
            int take = Math.min(remaining, b.available());
            b.setIssuedUnits((b.getIssuedUnits() == null ? 0 : b.getIssuedUnits()) + take);
            b.setStatus(b.available() == 0 ? "DEPLETED" : "AVAILABLE");
            batches.save(b);
            remaining -= take;
            if (remaining == 0) break;
        }
        if (remaining > 0) throw new IllegalArgumentException("Insufficient blood stock at supplying hospital");
        BloodInventoryBatch received = new BloodInventoryBatch();
        received.setHospitalId(receiverHospitalId);
        received.setBloodGroup(group);
        received.setUnits(t.getUnits());
        received.setReservedUnits(0);
        received.setIssuedUnits(0);
        received.setCollectionDate(LocalDate.now());
        received.setExpiryDate(LocalDate.now().plusDays(42));
        received.setSource("INTER_HOSPITAL_TRANSFER");
        received.setStatus("AVAILABLE");
        batches.save(received);
        syncStock(supplierHospitalId, group);
        syncStock(receiverHospitalId, group);
        t.setStatus("COMPLETED");
        t.setProgress("COMPLETED");
        return t;
    }

    /**
     * Reconciles BloodInventoryBatch rows when hospital BloodStock units are updated directly
     * (e.g., during Operations edits or Hospital Onboarding), keeping Blood Bank and Blood Stock unified.
     */
    @Transactional
    public void reconcileStockToBatches(Integer hospitalId, String rawGroup, int targetUnits) {
        String group = normalizeGroup(rawGroup);
        if (group == null || !validGroup(group)) return;
        markExpiredBatches(hospitalId);

        List<BloodInventoryBatch> groupBatches = batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(hospitalId, group);
        int currentAvail = groupBatches.stream().filter(b -> !expired(b)).mapToInt(BloodInventoryBatch::available).sum();

        if (targetUnits > currentAvail) {
            BloodInventoryBatch syncBatch = new BloodInventoryBatch();
            syncBatch.setHospitalId(hospitalId);
            syncBatch.setBloodGroup(group);
            syncBatch.setUnits(targetUnits - currentAvail);
            syncBatch.setReservedUnits(0);
            syncBatch.setIssuedUnits(0);
            syncBatch.setCollectionDate(LocalDate.now());
            syncBatch.setExpiryDate(LocalDate.now().plusDays(42));
            syncBatch.setSource("HOSPITAL_STOCK_SYNC");
            syncBatch.setStatus("AVAILABLE");
            batches.save(syncBatch);
        } else if (targetUnits < currentAvail) {
            int toDeduct = currentAvail - Math.max(0, targetUnits);
            for (BloodInventoryBatch b : groupBatches) {
                if (expired(b) || b.available() <= 0) continue;
                int take = Math.min(toDeduct, b.available());
                b.setIssuedUnits((b.getIssuedUnits() == null ? 0 : b.getIssuedUnits()) + take);
                b.setStatus(b.available() == 0 ? "DEPLETED" : "AVAILABLE");
                batches.save(b);
                toDeduct -= take;
                if (toDeduct == 0) break;
            }
        }
    }

    /**
     * Startup/backfill reconciliation: canonicalizes legacy BloodStock group names (A_PLUS -> A_POSITIVE),
     * marks expired batches, and seeds active BloodInventoryBatch rows for any hospital whose Blood Stock
     * units exceed active non-expired Blood Bank batches.
     */
    @Transactional
    public void reconcileAllHospitals(Collection<Integer> hospitalIds) {
        for (Integer hospitalId : hospitalIds) {
            if (hospitalId == null) continue;
            markExpiredBatches(hospitalId);

            // Deduplicate and canonicalize BloodStock rows per hospital
            Map<String, Integer> canonicalUnits = new LinkedHashMap<>();
            List<BloodStock> rows = stock.findByHospitalId(hospitalId);
            for (BloodStock row : rows) {
                String canon = normalizeGroup(row.getBloodGroup());
                if (canon == null || !validGroup(canon)) continue;
                canonicalUnits.merge(canon, row.getUnits() == null ? 0 : row.getUnits(), Integer::sum);
            }
            if (!rows.isEmpty()) {
                for (BloodStock row : rows) {
                    String canon = normalizeGroup(row.getBloodGroup());
                    if (canon != null && !canon.equals(row.getBloodGroup())) {
                        stock.delete(row);
                    }
                }
            }

            for (String g : STANDARD_GROUPS) {
                if (!canonicalUnits.containsKey(g)) continue;
                int target = Math.max(0, canonicalUnits.get(g));
                BloodStock canonicalRow = stock.findByHospitalIdAndBloodGroup(hospitalId, g).orElseGet(() -> {
                    BloodStock n = new BloodStock();
                    n.setHospitalId(hospitalId);
                    n.setBloodGroup(g);
                    return n;
                });
                canonicalRow.setUnits(target);
                stock.save(canonicalRow);

                List<BloodInventoryBatch> activeBatches = batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(hospitalId, g)
                        .stream().filter(b -> !expired(b)).toList();
                int activeAvail = activeBatches.stream().mapToInt(BloodInventoryBatch::available).sum();
                if (target > activeAvail) {
                    BloodInventoryBatch syncBatch = new BloodInventoryBatch();
                    syncBatch.setHospitalId(hospitalId);
                    syncBatch.setBloodGroup(g);
                    syncBatch.setUnits(target - activeAvail);
                    syncBatch.setReservedUnits(0);
                    syncBatch.setIssuedUnits(0);
                    syncBatch.setCollectionDate(LocalDate.now());
                    syncBatch.setExpiryDate(LocalDate.now().plusDays(42));
                    syncBatch.setSource("HOSPITAL_STOCK_SYNC");
                    syncBatch.setStatus("AVAILABLE");
                    batches.save(syncBatch);
                }
            }
        }
    }

    @Transactional
    public List<BloodInventoryBatch> inventory(Integer hospitalId) {
        markExpiredBatches(hospitalId);
        return batches.findByHospitalIdOrderByExpiryDateAsc(hospitalId);
    }

    public List<BloodRequest> requests(Integer hospitalId) {
        return requests.findByHospitalIdOrderByRequestedAtDesc(hospitalId);
    }

    public List<BloodRequest> patientRequests(Integer hospitalId, Integer patientId) {
        return requests.findByHospitalIdAndPatientIdOrderByRequestedAtDesc(hospitalId, patientId);
    }

    private void markExpiredBatches(Integer hospitalId) {
        for (BloodInventoryBatch b : batches.findByHospitalIdOrderByExpiryDateAsc(hospitalId)) {
            if (expired(b) && !"EXPIRED".equals(b.getStatus()) && !"DEPLETED".equals(b.getStatus())) {
                b.setStatus("EXPIRED");
                batches.save(b);
            }
        }
    }

    private BloodRequest owned(Integer h, Integer id) {
        BloodRequest r = requests.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Blood request not found"));
        if (!h.equals(r.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return r;
    }

    private void releaseReservations(Integer h, BloodRequest r) {
        if (!"RESERVED".equals(r.getStatus())) return;
        String donor = normalizeGroup(r.getAllocatedDonorGroup());
        int remaining = r.getReservedUnits() == null ? 0 : r.getReservedUnits();
        for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(h, donor)) {
            int res = b.getReservedUnits() == null ? 0 : b.getReservedUnits();
            if (res <= 0) continue;
            int take = Math.min(remaining, res);
            b.setReservedUnits(res - take);
            batches.save(b);
            remaining -= take;
            if (remaining == 0) break;
        }
        r.setReservedUnits(0);
        syncStock(h, donor);
    }

    private String findCompatibleDonor(Integer h, String recipient, int units) {
        for (String donor : compatibleDonors(recipient)) {
            int total = 0;
            for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(h, donor)) {
                if (!expired(b)) total += b.available();
            }
            if (total >= units) return donor;
        }
        return null;
    }

    private List<String> compatibleDonors(String r) {
        return switch (r) {
            case "O_NEGATIVE" -> List.of("O_NEGATIVE");
            case "O_POSITIVE" -> List.of("O_POSITIVE", "O_NEGATIVE");
            case "A_NEGATIVE" -> List.of("A_NEGATIVE", "O_NEGATIVE");
            case "A_POSITIVE" -> List.of("A_POSITIVE", "A_NEGATIVE", "O_POSITIVE", "O_NEGATIVE");
            case "B_NEGATIVE" -> List.of("B_NEGATIVE", "O_NEGATIVE");
            case "B_POSITIVE" -> List.of("B_POSITIVE", "B_NEGATIVE", "O_POSITIVE", "O_NEGATIVE");
            case "AB_NEGATIVE" -> List.of("AB_NEGATIVE", "A_NEGATIVE", "B_NEGATIVE", "O_NEGATIVE");
            case "AB_POSITIVE" -> List.of("AB_POSITIVE", "AB_NEGATIVE", "A_POSITIVE", "A_NEGATIVE", "B_POSITIVE", "B_NEGATIVE", "O_POSITIVE", "O_NEGATIVE");
            default -> List.of();
        };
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

    private boolean validGroup(String g) {
        return STANDARD_GROUPS.contains(g);
    }

    private boolean expired(BloodInventoryBatch b) {
        return b.getExpiryDate() != null && !b.getExpiryDate().isAfter(LocalDate.now());
    }

    private void syncStock(Integer h, String rawGroup) {
        String group = normalizeGroup(rawGroup);
        if (group == null) return;
        int total = 0;
        for (BloodInventoryBatch b : batches.findByHospitalIdAndBloodGroupOrderByExpiryDateAsc(h, group)) {
            if (!expired(b)) total += b.available();
        }
        String legacy = group.replace("_POSITIVE", "_PLUS").replace("_NEGATIVE", "_MINUS");
        stock.findByHospitalIdAndBloodGroup(h, legacy).ifPresent(stock::delete);
        BloodStock s = stock.findByHospitalIdAndBloodGroup(h, group).orElseGet(() -> {
            BloodStock n = new BloodStock();
            n.setHospitalId(h);
            n.setBloodGroup(group);
            return n;
        });
        s.setUnits(total);
        stock.save(s);
    }
}
