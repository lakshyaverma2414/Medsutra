package com.medsutra.transfer;

import com.medsutra.bloodbank.BloodBankService;
import com.medsutra.common.AuthUtil;
import com.medsutra.common.DtoLookup;
import com.medsutra.hospital.HospitalRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/blood-transfers")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','EMERGENCY_COORDINATOR')")
public class BloodTransferController {
    private final BloodNetworkTransferRepository r;
    private final AuthUtil a;
    private final BloodBankService bloodBank;
    private final HospitalRepository hospitals;

    public BloodTransferController(
            BloodNetworkTransferRepository r,
            AuthUtil a,
            BloodBankService bloodBank,
            HospitalRepository hospitals) {
        this.r = r;
        this.a = a;
        this.bloodBank = bloodBank;
        this.hospitals = hospitals;
    }

    @PostMapping
    @Transactional
    public BloodNetworkTransfer create(Authentication x, @RequestBody BloodNetworkTransfer t) {
        Integer h = a.hospitalId(x);
        if (t.getToHospitalId() == null || h.equals(t.getToHospitalId())) {
            throw new IllegalArgumentException("A different destination hospital is required");
        }
        if (t.getBloodGroup() == null || t.getUnits() == null || t.getUnits() <= 0) {
            throw new IllegalArgumentException("Blood group and positive units are required");
        }
        t.setId(null);
        t.setFromHospitalId(h);
        t.setStatus("PENDING");
        t.setProgress("REQUEST_SENT");
        return hydrate(r.save(t), DtoLookup.hospitalSummaries(hospitals));
    }

    @GetMapping
    public List<BloodNetworkTransfer> all(Authentication x, @RequestParam(required = false) String type) {
        Integer h = a.hospitalId(x);
        var hospitalMap = DtoLookup.hospitalSummaries(hospitals);
        return r.findAllByOrderByCreatedAtDesc().stream()
                .filter(t -> {
                    if ("incoming".equalsIgnoreCase(type)) return h.equals(t.getToHospitalId());
                    if ("outgoing".equalsIgnoreCase(type)) return h.equals(t.getFromHospitalId());
                    return h.equals(t.getFromHospitalId()) || h.equals(t.getToHospitalId());
                })
                .map(t -> hydrate(t, hospitalMap))
                .toList();
    }

    @PatchMapping("/{id}/accept")
    public BloodNetworkTransfer accept(Authentication x, @PathVariable Integer id) {
        Integer h = a.hospitalId(x);
        BloodNetworkTransfer t = r.findById(id).orElseThrow();
        if (!h.equals(t.getToHospitalId())) {
            throw new IllegalArgumentException("Only destination hospital can accept");
        }
        if (!"PENDING".equals(t.getStatus())) {
            throw new IllegalArgumentException("Only pending transfers can be accepted");
        }
        t.setStatus("ACCEPTED");
        t.setProgress("ACCEPTED_BY_HOSPITAL");
        return hydrate(r.save(t), DtoLookup.hospitalSummaries(hospitals));
    }

    @PatchMapping("/{id}/reject")
    public BloodNetworkTransfer reject(Authentication x, @PathVariable Integer id) {
        Integer h = a.hospitalId(x);
        BloodNetworkTransfer t = r.findById(id).orElseThrow();
        if (!h.equals(t.getToHospitalId())) {
            throw new IllegalArgumentException("Only destination hospital can reject");
        }
        if (Set.of("COMPLETED", "REJECTED").contains(t.getStatus())) {
            throw new IllegalArgumentException("Transfer cannot be rejected");
        }
        t.setStatus("REJECTED");
        t.setProgress("REJECTED_BY_HOSPITAL");
        return hydrate(r.save(t), DtoLookup.hospitalSummaries(hospitals));
    }

    @PatchMapping("/{id}/complete")
    @Transactional
    public BloodNetworkTransfer complete(Authentication x, @PathVariable Integer id) {
        Integer h = a.hospitalId(x);
        BloodNetworkTransfer t = r.findById(id).orElseThrow();
        if (!h.equals(t.getFromHospitalId())) {
            throw new IllegalArgumentException("Only source hospital can complete");
        }
        BloodNetworkTransfer saved = bloodBank.completeNetworkTransfer(h, t);
        return hydrate(r.save(saved), DtoLookup.hospitalSummaries(hospitals));
    }

    private BloodNetworkTransfer hydrate(
            BloodNetworkTransfer t,
            Map<Integer, Map<String, Object>> hospitalMap) {
        if (t.getFromHospitalId() != null) t.setFromHospital(hospitalMap.get(t.getFromHospitalId()));
        if (t.getToHospitalId() != null) t.setToHospital(hospitalMap.get(t.getToHospitalId()));
        return t;
    }
}
