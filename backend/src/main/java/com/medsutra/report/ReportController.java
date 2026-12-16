package com.medsutra.report;

import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.ambulance.Ambulance;
import com.medsutra.ambulance.AmbulanceRepository;
import com.medsutra.billing.Bill;
import com.medsutra.billing.BillRepository;
import com.medsutra.billing.Payment;
import com.medsutra.billing.PaymentRepository;
import com.medsutra.common.AuthUtil;
import com.medsutra.doctor.DoctorRepository;
import com.medsutra.emergency.Emergency;
import com.medsutra.emergency.EmergencyRepository;
import com.medsutra.lab.LabOrder;
import com.medsutra.lab.LabOrderRepository;
import com.medsutra.patient.PatientRepository;
import com.medsutra.pharmacy.Medicine;
import com.medsutra.pharmacy.MedicineRepository;
import com.medsutra.resource.*;
import com.medsutra.ward.Admission;
import com.medsutra.ward.AdmissionRepository;
import com.medsutra.ward.Bed;
import com.medsutra.ward.BedRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/reports")
public class ReportController {

    final AuthUtil a;
    final PatientRepository p;
    final AppointmentRepository ap;
    final EmergencyRepository e;
    final ResourceRepository res;
    final BloodStockRepository blood;
    final BedRepository beds;
    final LabOrderRepository labs;
    final BillRepository bills;
    final MedicineRepository medicines;
    final AdmissionRepository admissions;
    final DoctorRepository doctors;
    final AmbulanceRepository ambulances;
    final PaymentRepository payments;

    ReportController(
            AuthUtil a,
            PatientRepository p,
            AppointmentRepository ap,
            EmergencyRepository e,
            ResourceRepository res,
            BloodStockRepository blood,
            BedRepository beds,
            LabOrderRepository labs,
            BillRepository bills,
            MedicineRepository medicines,
            AdmissionRepository admissions,
            DoctorRepository doctors,
            AmbulanceRepository ambulances,
            PaymentRepository payments
    ) {
        this.a = a;
        this.p = p;
        this.ap = ap;
        this.e = e;
        this.res = res;
        this.blood = blood;
        this.beds = beds;
        this.labs = labs;
        this.bills = bills;
        this.medicines = medicines;
        this.admissions = admissions;
        this.doctors = doctors;
        this.ambulances = ambulances;
        this.payments = payments;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(Authentication x) {

        Integer h = a.hospitalId(x);

        var apps = ap.findByHospitalIdOrderByAppointmentDateAscAppointmentTimeAsc(h);
        var emergencies = e.findByCreatedById(h);
        var resources = res.findByHospitalId(h);
        var stocks = blood.findByHospitalId(h);
        var bedList = beds.findByHospitalId(h);

        long availableBeds = bedList.stream()
                .filter(b -> "AVAILABLE".equalsIgnoreCase(b.getStatus()))
                .count();

        long occupiedBeds = bedList.stream()
                .filter(b -> "OCCUPIED".equalsIgnoreCase(b.getStatus()))
                .count();

        long pendingLabs = labs.findByHospitalIdOrderByOrderedAtDesc(h)
                .stream()
                .filter(l -> !"COMPLETED".equalsIgnoreCase(l.getStatus()))
                .count();

        BigDecimal billed = bills.findByHospitalIdOrderByCreatedAtDesc(h)
                .stream()
                .map(b -> b.getTotal() == null ? BigDecimal.ZERO : b.getTotal())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long lowStock = medicines.findByHospitalId(h)
                .stream()
                .filter(m ->
                        m.getStock() != null &&
                        m.getReorderLevel() != null &&
                        m.getStock() <= m.getReorderLevel())
                .count();

        Map<String, Object> dashboard = new LinkedHashMap<>();

        dashboard.put("date", LocalDate.now());
        dashboard.put("patients", p.findByHospitalId(h).size());
        dashboard.put("appointments", apps.size());
        dashboard.put("emergencies", emergencies.size());
        dashboard.put("resources", resources);
        dashboard.put("bloodStock", stocks);
        dashboard.put("beds", bedList);
        dashboard.put("availableBeds", availableBeds);
        dashboard.put("occupiedBeds", occupiedBeds);
        dashboard.put("pendingLabOrders", pendingLabs);
        dashboard.put("inventoryLowStockItems", lowStock);
        dashboard.put("totalBilled", billed);

        return dashboard;
    }

    @GetMapping("/analytics")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public Map<String, Object> analytics(
            Authentication x,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to
    ) {

        Integer h = a.hospitalId(x);

        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;

        if (start.isAfter(end)) {
            throw new IllegalArgumentException("from date cannot be after to date");
        }

        LocalDateTime startAt = start.atStartOfDay();
        LocalDateTime endAt = end.plusDays(1).atStartOfDay();

        List<Appointment> appointments =
                ap.findByHospitalIdOrderByAppointmentDateAscAppointmentTimeAsc(h);

        List<Emergency> emergencies =
                e.findByCreatedById(h);

        List<Admission> admissionList =
                admissions.findByHospitalIdOrderByAdmittedAtDesc(h);

        List<LabOrder> labList =
                labs.findByHospitalIdOrderByOrderedAtDesc(h);

        List<Bill> billList =
                bills.findByHospitalIdOrderByCreatedAtDesc(h);

        List<Medicine> medicineList =
                medicines.findByHospitalId(h);

        List<Bed> bedList =
                beds.findByHospitalId(h);

        List<Ambulance> ambulanceList =
                ambulances.findByHospitalId(h);

        List<Appointment> periodAppointments =
                appointments.stream()
                        .filter(v ->
                                v.getAppointmentDate() != null &&
                                !v.getAppointmentDate().isBefore(start) &&
                                !v.getAppointmentDate().isAfter(end))
                        .toList();

        List<Emergency> periodEmergencies =
                emergencies.stream()
                        .filter(v -> inRange(v.getCreatedAt(), startAt, endAt))
                        .toList();

        List<Admission> periodAdmissions =
                admissionList.stream()
                        .filter(v -> inRange(v.getAdmittedAt(), startAt, endAt))
                        .toList();

        List<LabOrder> periodLabs =
                labList.stream()
                        .filter(v -> inRange(v.getOrderedAt(), startAt, endAt))
                        .toList();

        List<Bill> periodBills =
                billList.stream()
                        .filter(v -> inRange(v.getCreatedAt(), startAt, endAt))
                        .toList();

        BigDecimal invoiced =
                periodBills.stream()
                        .map(b -> nz(b.getTotal()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal paid =
                periodBills.stream()
                        .map(b -> nz(b.getPaidAmount()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal outstanding =
                periodBills.stream()
                        .map(b -> nz(b.getBalanceDue()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

        long completedAppointments =
                periodAppointments.stream()
                        .filter(v -> "COMPLETED".equalsIgnoreCase(v.getStatus()))
                        .count();

        long cancelledAppointments =
                periodAppointments.stream()
                        .filter(v -> "CANCELLED".equalsIgnoreCase(v.getStatus()))
                        .count();

        long completedLabs =
                periodLabs.stream()
                        .filter(v -> "COMPLETED".equalsIgnoreCase(v.getStatus()))
                        .count();

        long activeAdmissions =
                admissionList.stream()
                        .filter(v -> "ADMITTED".equalsIgnoreCase(v.getStatus()))
                        .count();

        long occupied =
                bedList.stream()
                        .filter(v -> "OCCUPIED".equalsIgnoreCase(v.getStatus()))
                        .count();

        long available =
                bedList.stream()
                        .filter(v -> "AVAILABLE".equalsIgnoreCase(v.getStatus()))
                        .count();

        long lowStock =
                medicineList.stream()
                        .filter(v ->
                                v.getStock() != null &&
                                v.getReorderLevel() != null &&
                                v.getStock() <= v.getReorderLevel())
                        .count();

        long expired =
                medicineList.stream()
                        .filter(v ->
                                v.getExpiryDate() != null &&
                                v.getExpiryDate().isBefore(end))
                        .count();

        long availableAmbulances =
                ambulanceList.stream()
                        .filter(v -> "AVAILABLE".equalsIgnoreCase(v.getStatus()))
                        .count();

        Map<String, Object> out = new LinkedHashMap<>();

        out.put("from", start);
        out.put("to", end);

        Map<String, Object> summary = new LinkedHashMap<>();

        summary.put("patients", p.findByHospitalId(h).size());
        summary.put("doctors", doctors.findByHospitalId(h).size());
        summary.put("appointments", periodAppointments.size());
        summary.put("completedAppointments", completedAppointments);
        summary.put("cancelledAppointments", cancelledAppointments);
        summary.put("emergencies", periodEmergencies.size());
        summary.put("admissions", periodAdmissions.size());
        summary.put("activeAdmissions", activeAdmissions);
        summary.put("labOrders", periodLabs.size());
        summary.put("completedLabOrders", completedLabs);
        summary.put("occupiedBeds", occupied);
        summary.put("availableBeds", available);
        summary.put(
                "bedOccupancyRate",
                bedList.isEmpty()
                        ? 0
                        : round((occupied * 100.0) / bedList.size())
        );
        summary.put("lowStockMedicines", lowStock);
        summary.put("expiredMedicines", expired);
        summary.put("availableAmbulances", availableAmbulances);
        summary.put("invoiced", invoiced);
        summary.put("paid", paid);
        summary.put("outstanding", outstanding);

        out.put("summary", summary);

        out.put(
                "daily",
                daily(
                        start,
                        end,
                        periodAppointments,
                        periodEmergencies,
                        periodAdmissions,
                        periodLabs,
                        periodBills
                )
        );

        out.put(
                "appointmentStatuses",
                counts(periodAppointments, Appointment::getStatus)
        );

        out.put(
                "emergencyPriorities",
                counts(periodEmergencies, Emergency::getPriority)
        );

        out.put(
                "emergencyStatuses",
                counts(periodEmergencies, Emergency::getStatus)
        );

        out.put(
                "labStatuses",
                counts(periodLabs, LabOrder::getStatus)
        );

        out.put(
                "billingStatuses",
                counts(periodBills, Bill::getPaymentStatus)
        );

        out.put(
                "inventory",
                medicineList.stream()
                        .sorted(
                                Comparator.comparing(
                                        Medicine::getStock,
                                        Comparator.nullsFirst(Integer::compareTo)
                                )
                        )
                        .limit(15)
                        .map(m -> Map.of(
                                "id", m.getId(),
                                "name", m.getName(),
                                "stock", m.getStock() == null ? 0 : m.getStock(),
                                "reorderLevel",
                                m.getReorderLevel() == null
                                        ? 0
                                        : m.getReorderLevel(),
                                "expiryDate",
                                String.valueOf(m.getExpiryDate())
                        ))
                        .toList()
        );

        return out;
    }

    @GetMapping(value = "/analytics/export", produces = "text/csv")
    @PreAuthorize("hasRole('HOSPITAL_ADMIN')")
    public ResponseEntity<String> export(
            Authentication x,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to
    ) {

        Map<String, Object> data = analytics(x, from, to);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows =
                (List<Map<String, Object>>) data.get("daily");

        StringBuilder csv =
                new StringBuilder(
                        "date,appointments,emergencies,admissions,labOrders,invoiced,paid\n"
                );

        for (Map<String, Object> r : rows) {
            csv.append(r.get("date"))
                    .append(',')
                    .append(r.get("appointments"))
                    .append(',')
                    .append(r.get("emergencies"))
                    .append(',')
                    .append(r.get("admissions"))
                    .append(',')
                    .append(r.get("labOrders"))
                    .append(',')
                    .append(r.get("invoiced"))
                    .append(',')
                    .append(r.get("paid"))
                    .append('\n');
        }

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=medsutra-report.csv"
                )
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.toString());
    }

    private List<Map<String, Object>> daily(
            LocalDate start,
            LocalDate end,
            List<Appointment> aps,
            List<Emergency> es,
            List<Admission> ads,
            List<LabOrder> ls,
            List<Bill> bs
    ) {

        List<Map<String, Object>> out = new ArrayList<>();

        for (LocalDate d = start;
             !d.isAfter(end);
             d = d.plusDays(1)) {

            LocalDate day = d;

            BigDecimal inv =
                    bs.stream()
                            .filter(
                                    b ->
                                            b.getCreatedAt() != null &&
                                            b.getCreatedAt()
                                                    .toLocalDate()
                                                    .equals(day)
                            )
                            .map(b -> nz(b.getTotal()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal paid =
                    bs.stream()
                            .filter(
                                    b ->
                                            b.getCreatedAt() != null &&
                                            b.getCreatedAt()
                                                    .toLocalDate()
                                                    .equals(day)
                            )
                            .map(b -> nz(b.getPaidAmount()))
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

            out.add(
                    Map.of(
                            "date",
                            day,
                            "appointments",
                            aps.stream()
                                    .filter(v -> day.equals(v.getAppointmentDate()))
                                    .count(),
                            "emergencies",
                            es.stream()
                                    .filter(
                                            v ->
                                                    v.getCreatedAt() != null &&
                                                    day.equals(
                                                            v.getCreatedAt()
                                                                    .toLocalDate()
                                                    )
                                    )
                                    .count(),
                            "admissions",
                            ads.stream()
                                    .filter(
                                            v ->
                                                    v.getAdmittedAt() != null &&
                                                    day.equals(
                                                            v.getAdmittedAt()
                                                                    .toLocalDate()
                                                    )
                                    )
                                    .count(),
                            "labOrders",
                            ls.stream()
                                    .filter(
                                            v ->
                                                    v.getOrderedAt() != null &&
                                                    day.equals(
                                                            v.getOrderedAt()
                                                                    .toLocalDate()
                                                    )
                                    )
                                    .count(),
                            "invoiced",
                            inv,
                            "paid",
                            paid
                    )
            );
        }

        return out;
    }

    private <T> Map<String, Long> counts(
            List<T> values,
            Function<T, String> fn
    ) {
        return values.stream()
                .map(fn)
                .filter(Objects::nonNull)
                .collect(
                        Collectors.groupingBy(
                                String::toUpperCase,
                                LinkedHashMap::new,
                                Collectors.counting()
                        )
                );
    }

    private boolean inRange(
            LocalDateTime v,
            LocalDateTime s,
            LocalDateTime e
    ) {
        return v != null && !v.isBefore(s) && v.isBefore(e);
    }

    private BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}