package com.medsutra.transfer;

import com.medsutra.common.AuthUtil;
import com.medsutra.common.DtoLookup;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.notification.NotificationService;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/transfers")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','EMERGENCY_COORDINATOR')")
public class TransferController {
    private static final Set<String> VALID_PROGRESS = Set.of(
            "REQUEST_SENT",
            "ACCEPTED_BY_HOSPITAL",
            "AMBULANCE_ASSIGNED",
            "PATIENT_IN_TRANSIT",
            "TRANSFER_COMPLETED"
    );

    private final PatientTransferRepository transfers;
    private final PatientRepository patients;
    private final HospitalRepository hospitals;
    private final NotificationService notifications;
    private final AuthUtil auth;

    public TransferController(
            PatientTransferRepository transfers,
            PatientRepository patients,
            HospitalRepository hospitals,
            NotificationService notifications,
            AuthUtil auth) {
        this.transfers = transfers;
        this.patients = patients;
        this.hospitals = hospitals;
        this.notifications = notifications;
        this.auth = auth;
    }

    public record CreateTransferRequest(@NotNull Integer patientId, Integer toHospitalId) {}
    public record AcceptTransferRequest(Integer toHospitalId) {}
    public record ProgressTransferRequest(@NotBlank String progress) {}

    @PostMapping
    @Transactional
    public PatientTransfer create(Authentication x, @RequestBody @Valid CreateTransferRequest b) {
        Integer fromHospitalId = auth.hospitalId(x);
        patients.findByIdAndHospitalId(b.patientId(), fromHospitalId)
                .orElseThrow(() -> new IllegalArgumentException("Patient does not belong to this hospital"));

        if (b.toHospitalId() != null) {
            if (fromHospitalId.equals(b.toHospitalId())) {
                throw new IllegalArgumentException("Destination hospital must differ from source hospital");
            }
            if (!hospitals.existsById(b.toHospitalId())) {
                throw new IllegalArgumentException("Destination hospital not found");
            }
        }

        PatientTransfer t = new PatientTransfer();
        t.setPatientId(b.patientId());
        t.setFromHospitalId(fromHospitalId);
        t.setToHospitalId(b.toHospitalId());
        t.setStatus("PENDING");
        t.setProgress("REQUEST_SENT");
        PatientTransfer saved = transfers.save(t);

        notifications.info(
                fromHospitalId,
                b.patientId(),
                "EMERGENCY_COORDINATOR",
                "TRANSFER_REQUESTED",
                "Patient transfer requested",
                "Transfer #" + saved.getId() + " initiated for patient #" + b.patientId() + "."
        );
        return hydrateSingle(saved);
    }

    @GetMapping
    public List<PatientTransfer> all(Authentication x) {
        Integer hospitalId = auth.hospitalId(x);
        var hospitalMap = DtoLookup.hospitalSummaries(hospitals);
        var patientMap = patients.findAll().stream()
                .collect(Collectors.toMap(Patient::getId, DtoLookup::patientSummary, (a, b) -> a));
        return transfers.findAllByOrderByCreatedAtDesc().stream()
                .filter(t -> "PENDING".equals(t.getStatus())
                        || hospitalId.equals(t.getFromHospitalId())
                        || hospitalId.equals(t.getToHospitalId()))
                .map(t -> hydrate(t, hospitalMap, patientMap))
                .toList();
    }

    @PatchMapping("/{id}/accept")
    @Transactional
    public PatientTransfer accept(
            Authentication x,
            @PathVariable Integer id,
            @RequestBody(required = false) AcceptTransferRequest b) {
        Integer callerHospitalId = auth.hospitalId(x);
        PatientTransfer t = transfers.findById(id)
                .orElseThrow(() -> new java.util.NoSuchElementException("Transfer not found"));

        if (!"PENDING".equals(t.getStatus())) {
            throw new IllegalArgumentException("Only pending transfers can be accepted");
        }

        Integer targetHospitalId = (b != null && b.toHospitalId() != null) ? b.toHospitalId() : callerHospitalId;
        if (!callerHospitalId.equals(targetHospitalId)) {
            throw new IllegalArgumentException("Transfers can only be accepted for your own hospital");
        }
        if (callerHospitalId.equals(t.getFromHospitalId())) {
            throw new IllegalArgumentException("Source hospital cannot accept its own transfer request");
        }
        if (!hospitals.existsById(targetHospitalId)) {
            throw new IllegalArgumentException("Destination hospital not found");
        }

        t.setToHospitalId(targetHospitalId);
        t.setStatus("ACCEPTED");
        t.setProgress("ACCEPTED_BY_HOSPITAL");
        PatientTransfer saved = transfers.save(t);

        notifications.info(
                t.getFromHospitalId(),
                t.getPatientId(),
                "EMERGENCY_COORDINATOR",
                "TRANSFER_ACCEPTED",
                "Patient transfer accepted",
                "Transfer #" + id + " was accepted by hospital #" + targetHospitalId + "."
        );
        return hydrateSingle(saved);
    }

    @PatchMapping("/{id}/progress")
    @Transactional
    public PatientTransfer progress(
            Authentication x,
            @PathVariable Integer id,
            @RequestBody @Valid ProgressTransferRequest b) {
        Integer callerHospitalId = auth.hospitalId(x);
        PatientTransfer t = transfers.findById(id)
                .orElseThrow(() -> new java.util.NoSuchElementException("Transfer not found"));

        if (!callerHospitalId.equals(t.getFromHospitalId()) && !callerHospitalId.equals(t.getToHospitalId())) {
            throw new IllegalArgumentException("Not authorized to update this transfer");
        }
        if (!"ACCEPTED".equals(t.getStatus())) {
            throw new IllegalArgumentException("Transfer must be accepted before updating progress");
        }

        String next = b.progress().trim().toUpperCase(Locale.ROOT);
        if (!VALID_PROGRESS.contains(next)) {
            throw new IllegalArgumentException("Invalid transfer progress: " + next);
        }

        t.setProgress(next);
        if ("TRANSFER_COMPLETED".equals(next)) {
            t.setStatus("COMPLETED");
            notifications.info(
                    t.getToHospitalId(),
                    t.getPatientId(),
                    "DOCTOR",
                    "TRANSFER_COMPLETED",
                    "Patient transfer completed",
                    "Transfer #" + id + " for patient #" + t.getPatientId() + " has completed."
            );
        }
        return hydrateSingle(transfers.save(t));
    }

    private PatientTransfer hydrateSingle(PatientTransfer t) {
        var hospitalMap = DtoLookup.hospitalSummaries(hospitals);
        Map<Integer, Map<String, Object>> patientMap = t.getPatientId() == null
                ? Map.of()
                : patients.findById(t.getPatientId())
                        .map(p -> Map.of(p.getId(), DtoLookup.patientSummary(p)))
                        .orElse(Map.of());
        return hydrate(t, hospitalMap, patientMap);
    }

    private PatientTransfer hydrate(
            PatientTransfer t,
            Map<Integer, Map<String, Object>> hospitalMap,
            Map<Integer, Map<String, Object>> patientMap) {
        if (t.getPatientId() != null) t.setPatient(patientMap.get(t.getPatientId()));
        if (t.getFromHospitalId() != null) t.setFromHospital(hospitalMap.get(t.getFromHospitalId()));
        if (t.getToHospitalId() != null) t.setToHospital(hospitalMap.get(t.getToHospitalId()));
        return t;
    }
}
