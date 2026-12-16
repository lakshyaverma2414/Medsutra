package com.medsutra.user;

import com.medsutra.ambulance.Ambulance;
import com.medsutra.ambulance.AmbulanceRepository;
import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;
import com.medsutra.resource.BloodStock;
import com.medsutra.resource.BloodStockRepository;
import com.medsutra.resource.Resource;
import com.medsutra.resource.ResourceRepository;
import com.medsutra.ward.Bed;
import com.medsutra.ward.BedRepository;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/user/hospitals")
public class UserHospitalController {
    private final HospitalRepository hospitals;
    private final ResourceRepository resources;
    private final AmbulanceRepository ambulances;
    private final DoctorRepository doctors;
    private final BloodStockRepository bloodStock;
    private final BedRepository beds;

    public UserHospitalController(
            HospitalRepository hospitals,
            ResourceRepository resources,
            AmbulanceRepository ambulances,
            DoctorRepository doctors,
            BloodStockRepository bloodStock,
            BedRepository beds) {
        this.hospitals = hospitals;
        this.resources = resources;
        this.ambulances = ambulances;
        this.doctors = doctors;
        this.bloodStock = bloodStock;
        this.beds = beds;
    }

    @GetMapping
    public List<Map<String, Object>> list(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) String specialty,
            @RequestParam(required = false) String search) {
        boolean hasCoords = lat != null && lng != null && Double.isFinite(lat) && Double.isFinite(lng);
        String specFilter = specialty == null ? "" : specialty.trim().toLowerCase(Locale.ROOT);
        String searchFilter = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<Map<String, Object>> out = new ArrayList<>();
        for (Hospital h : hospitals.findAll()) {
            Map<String, Integer> resMap = new HashMap<>();
            for (Resource r : resources.findByHospitalId(h.getId())) {
                if (r.getName() != null) {
                    resMap.put(r.getName().toUpperCase(Locale.ROOT), r.getUnits() == null ? 0 : r.getUnits());
                }
            }

            List<Ambulance> fleet = ambulances.findByHospitalId(h.getId());
            int totalFleet = Math.max(fleet.size(), resMap.getOrDefault("AMBULANCE", 0));
            int availAmb = fleet.isEmpty()
                    ? resMap.getOrDefault("AMBULANCE", 0)
                    : (int) fleet.stream().filter(a -> "AVAILABLE".equalsIgnoreCase(a.getStatus())).count();

            List<Bed> hospitalBeds = beds.findByHospitalId(h.getId());
            int freeBeds = hospitalBeds.isEmpty()
                    ? resMap.getOrDefault("GENERAL_BED", 0)
                    : (int) hospitalBeds.stream().filter(b -> b.getPatientId() == null).count();

            int icuBeds = resMap.getOrDefault("ICU_BED", 0);
            int ventilators = resMap.getOrDefault("VENTILATOR", 0);
            int oxygenCylinders = resMap.getOrDefault("OXYGEN_CYLINDER", 0);
            int generalBeds = Math.max(resMap.getOrDefault("GENERAL_BED", 0), freeBeds);

            int totalBloodUnits = bloodStock.findByHospitalId(h.getId()).stream()
                    .mapToInt(bs -> bs.getUnits() == null ? 0 : bs.getUnits())
                    .sum();

            LinkedHashSet<String> specs = new LinkedHashSet<>();
            int doctorCount = 0;
            for (Doctor d : doctors.findByHospitalId(h.getId())) {
                if ("INACTIVE".equalsIgnoreCase(d.getStatus())) {
                    continue;
                }
                doctorCount++;
                if (d.getDepartment() != null && !d.getDepartment().isBlank()) {
                    specs.add(d.getDepartment().trim());
                }
                if (d.getSpecialization() != null) {
                    for (String s : d.getSpecialization()) {
                        if (s != null && !s.isBlank()) {
                            specs.add(s.trim());
                        }
                    }
                }
            }

            if (!specFilter.isEmpty()) {
                boolean matchesSpec = specs.stream().anyMatch(s -> s.toLowerCase(Locale.ROOT).contains(specFilter));
                if (!matchesSpec) {
                    continue;
                }
            }

            if (!searchFilter.isEmpty()) {
                String haystack = (
                        String.valueOf(h.getName()) + " " +
                        String.valueOf(h.getAddress()) + " " +
                        String.join(" ", specs)
                ).toLowerCase(Locale.ROOT);
                if (!haystack.contains(searchFilter)) {
                    continue;
                }
            }

            Double distanceKm = null;
            Integer etaMinutes = null;
            if (hasCoords && h.getLat() != null && h.getLng() != null) {
                distanceKm = Math.round(haversineKm(lat, lng, h.getLat(), h.getLng()) * 100.0) / 100.0;
                etaMinutes = Math.max(4, (int) Math.round(distanceKm * 2.5));
            }

            String availabilityStatus;
            if (icuBeds > 0 && availAmb > 0) {
                availabilityStatus = "Available";
            } else if (icuBeds > 0 || generalBeds > 0 || availAmb > 0) {
                availabilityStatus = "Limited";
            } else {
                availabilityStatus = "Full";
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", h.getId());
            item.put("name", h.getName());
            item.put("phone", h.getPhone());
            item.put("email", h.getEmail());
            item.put("address", h.getAddress());
            item.put("lat", h.getLat());
            item.put("lng", h.getLng());
            item.put("distanceKm", distanceKm);
            item.put("etaMinutes", etaMinutes);
            item.put("status", availabilityStatus);
            item.put("icuBeds", icuBeds);
            item.put("ventilators", ventilators);
            item.put("oxygenCylinders", oxygenCylinders);
            item.put("generalBeds", generalBeds);
            item.put("availableAmbulances", availAmb);
            item.put("ambulances", totalFleet);
            item.put("bloodUnits", totalBloodUnits);
            item.put("doctorCount", doctorCount);
            item.put("specializations", new ArrayList<>(specs));
            out.add(item);
        }

        out.sort((a, b) -> {
            Double d1 = (Double) a.get("distanceKm");
            Double d2 = (Double) b.get("distanceKm");
            if (d1 != null && d2 != null) {
                return Double.compare(d1, d2);
            }
            return Integer.compare(
                    ((Number) b.get("icuBeds")).intValue() + ((Number) b.get("availableAmbulances")).intValue(),
                    ((Number) a.get("icuBeds")).intValue() + ((Number) a.get("availableAmbulances")).intValue()
            );
        });

        return out;
    }

    private static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
