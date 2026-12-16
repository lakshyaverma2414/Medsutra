package com.medsutra.ward;

import com.medsutra.billing.Bill;
import com.medsutra.billing.BillRepository;
import com.medsutra.lab.LabOrder;
import com.medsutra.lab.LabOrderRepository;
import com.medsutra.billing.BillingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

@Service
public class InpatientWorkflowService {
    private final AdmissionRepository admissions;
    private final BedRepository beds;
    private final WardRepository wards;
    private final InpatientNoteRepository notes;
    private final BillingService billing;
    private final BillRepository bills;
    private final LabOrderRepository labOrders;
    private final DischargeDocumentRepository dischargeDocuments;

    public InpatientWorkflowService(AdmissionRepository admissions, BedRepository beds, WardRepository wards,
                                    InpatientNoteRepository notes, BillingService billing, BillRepository bills,
                                    LabOrderRepository labOrders, DischargeDocumentRepository dischargeDocuments) {
        this.admissions=admissions; this.beds=beds; this.wards=wards; this.notes=notes; this.billing=billing;
        this.bills=bills; this.labOrders=labOrders; this.dischargeDocuments=dischargeDocuments;
    }

    @Transactional
    public InpatientNote addNote(Integer hospitalId,Integer admissionId,InpatientNote request) {
        Admission ad=admissions.findById(admissionId).orElseThrow(() -> new IllegalArgumentException("Admission not found"));
        if(!hospitalId.equals(ad.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if(!"ADMITTED".equals(ad.getStatus())) throw new IllegalArgumentException("Only active admissions can receive notes");
        if(request.getNote()==null || request.getNote().isBlank()) throw new IllegalArgumentException("Note is required");
        request.setId(null); request.setHospitalId(hospitalId); request.setAdmissionId(admissionId); request.setPatientId(ad.getPatientId()); request.setCreatedAt(LocalDateTime.now());
        return notes.save(request);
    }

    @Transactional
    public DischargeResult discharge(Integer hospitalId,Integer id,DischargeRequest request) {
        Admission ad=admissions.findById(id).orElseThrow(() -> new IllegalArgumentException("Admission not found"));
        if(!hospitalId.equals(ad.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if(!"ADMITTED".equals(ad.getStatus())) throw new IllegalArgumentException("Admission is not active");
        if(request==null || request.dischargeSummary()==null || request.dischargeSummary().isBlank()) throw new IllegalArgumentException("Discharge summary is required");
        DischargeReadiness readiness = readiness(hospitalId, id);
        if(!readiness.ready()) throw new IllegalArgumentException("Patient is not ready for discharge: " + String.join("; ", readiness.blockers()));

        LocalDateTime now=LocalDateTime.now();
        LocalDateTime start=ad.getAdmittedAt()==null ? now : ad.getAdmittedAt();
        long days=Math.max(1, Duration.between(start,now).toDays()+1);
        BigDecimal dailyRate=BigDecimal.ZERO;
        if(ad.getBedId()!=null) {
            Bed bed=beds.findById(ad.getBedId()).orElse(null);
            if(bed!=null && hospitalId.equals(bed.getHospitalId()) && bed.getWardId()!=null) {
                dailyRate=wards.findById(bed.getWardId()).map(Ward::getDailyRate).orElse(BigDecimal.ZERO);
                bed.setStatus("AVAILABLE"); bed.setPatientId(null); beds.save(bed);
            }
        }
        BigDecimal roomCharge=dailyRate.multiply(BigDecimal.valueOf(days));
        ad.setStatus("DISCHARGED"); ad.setDischargedAt(now); ad.setDischargeSummary(request.dischargeSummary());
        ad.setDiagnosis(request.diagnosis()); ad.setTreatmentSummary(request.treatmentSummary()); ad.setConditionAtDischarge(request.conditionAtDischarge()); ad.setFollowUpInstructions(request.followUpInstructions());
        admissions.save(ad);
        Bill bill=billing.addRoomCharge(hospitalId,ad.getPatientId(),ad.getId(),roomCharge);
        DischargeDocument document = dischargeDocuments.findFirstByHospitalIdAndAdmissionIdOrderByGeneratedAtDesc(hospitalId,id).orElseGet(DischargeDocument::new);
        document.setHospitalId(hospitalId); document.setAdmissionId(id); document.setPatientId(ad.getPatientId());
        document.setDocumentNumber(document.getDocumentNumber()==null ? "DS-" + System.currentTimeMillis() : document.getDocumentNumber());
        document.setGeneratedAt(now); document.setDiagnosis(ad.getDiagnosis()); document.setTreatmentSummary(ad.getTreatmentSummary());
        document.setDischargeSummary(ad.getDischargeSummary()); document.setConditionAtDischarge(ad.getConditionAtDischarge()); document.setFollowUpInstructions(ad.getFollowUpInstructions());
        BigDecimal finalOutstanding = bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId,ad.getPatientId()).stream()
                .map(billing::recalculate).map(Bill::getBalanceDue).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO,BigDecimal::add);
        document.setOutstandingBalance(finalOutstanding);
        document.setFinancialStatus(finalOutstanding.signum() == 0 ? "PAID" : "OUTSTANDING");
        dischargeDocuments.save(document);
        return new DischargeResult(ad,days,roomCharge,bill,document);
    }

    public DischargeReadiness readiness(Integer hospitalId,Integer id) {
        Admission ad=admissions.findById(id).orElseThrow(() -> new IllegalArgumentException("Admission not found"));
        if(!hospitalId.equals(ad.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if(!"ADMITTED".equals(ad.getStatus())) return new DischargeReadiness(id,false,List.of("Admission is not active"),List.of(),BigDecimal.ZERO);
        List<String> blockers = new java.util.ArrayList<>();
        List<String> warnings = new java.util.ArrayList<>();
        List<LabOrder> pending = labOrders.findByHospitalIdAndPatientIdOrderByOrderedAtDesc(hospitalId,ad.getPatientId()).stream()
                .filter(o -> o.getOrderedAt()==null || ad.getAdmittedAt()==null || !o.getOrderedAt().isBefore(ad.getAdmittedAt()))
                .filter(o -> !"COMPLETED".equalsIgnoreCase(o.getStatus()) && !"CANCELLED".equalsIgnoreCase(o.getStatus()))
                .toList();
        if(!pending.isEmpty()) blockers.add("Pending laboratory orders must be completed or cancelled");
        BigDecimal outstanding = bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId,ad.getPatientId()).stream()
                .map(billing::recalculate)
                .map(Bill::getBalanceDue).filter(java.util.Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(outstanding.signum()>0) warnings.add("Outstanding patient balance: " + outstanding);
        return new DischargeReadiness(id,blockers.isEmpty(),blockers,warnings,outstanding);
    }

    public record DischargeRequest(String dischargeSummary,String diagnosis,String treatmentSummary,String conditionAtDischarge,String followUpInstructions) {}
    public record DischargeResult(Admission admission,long inpatientDays,BigDecimal roomCharge,Bill bill,DischargeDocument dischargeDocument) {}
}
