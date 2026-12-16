package com.medsutra.hospital;

import com.medsutra.ambulance.AmbulanceRepository;
import com.medsutra.common.AuthUtil;
import com.medsutra.common.DtoLookup;
import com.medsutra.emergency.HospitalUserEmergency;
import com.medsutra.emergency.HospitalUserEmergencyRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/hospitals")
public class HospitalController {
    private final HospitalRepository repo;
    private final AuthUtil auth;
    private final HospitalUserEmergencyRepository ue;
    private final AmbulanceRepository ambulances;

    public HospitalController(
            HospitalRepository r,
            AuthUtil a,
            HospitalUserEmergencyRepository u,
            AmbulanceRepository ambulances) {
        this.repo = r;
        this.auth = a;
        this.ue = u;
        this.ambulances = ambulances;
    }

    @GetMapping("/me")
    public Hospital me(Authentication a) {
        return repo.findById(auth.hospitalId(a))
                .orElseThrow(() -> new NoSuchElementException("Hospital not found"));
    }

    @GetMapping("/user-emergencies")
    public List<HospitalUserEmergency> emergencies(Authentication a, @RequestParam(required = false) Boolean active) {
        Integer hospitalId = auth.hospitalId(a);
        List<HospitalUserEmergency> list = ue.findByHospitalIdAndActive(hospitalId, active == null ? true : active);
        list.forEach(this::hydrate);
        return list;
    }

    @GetMapping("/user-emergencies/{id}")
    public HospitalUserEmergency one(Authentication a, @PathVariable Integer id) {
        HospitalUserEmergency e = ue.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Emergency not found"));
        if (!e.getHospitalId().equals(auth.hospitalId(a))) {
            throw new IllegalArgumentException("Not authorized");
        }
        return hydrate(e);
    }

    private HospitalUserEmergency hydrate(HospitalUserEmergency e) {
        if (e.getHospitalId() != null) {
            Map<String, Object> h = new LinkedHashMap<>();
            h.put("id", e.getHospitalId());
            h.put("name", e.getHospitalName());
            h.put("phone", e.getHospitalPhone());
            h.put("email", e.getHospitalEmail());
            h.put("address", e.getHospitalAddress());
            h.put("lat", e.getHospitalLat());
            h.put("lng", e.getHospitalLng());
            e.setHospital(h);
        }
        if (e.getAmbulanceId() != null) {
            ambulances.findById(e.getAmbulanceId())
                    .map(DtoLookup::ambulanceSummary)
                    .ifPresent(e::setAmbulance);
        }
        return e;
    }
}
