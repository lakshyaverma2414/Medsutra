package com.medsutra.lab;

import com.medsutra.billing.BillingService;
import org.springframework.stereotype.Service;
import com.medsutra.notification.NotificationService;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class LabService {
    private final LabOrderRepository orders; private final LabReportRepository reports; private final LabTestRepository tests; private final BillingService billing; private final NotificationService notifications;
    public LabService(LabOrderRepository orders, LabReportRepository reports, LabTestRepository tests, BillingService billing, NotificationService notifications){this.orders=orders;this.reports=reports;this.tests=tests;this.billing=billing;this.notifications=notifications;}

    @Transactional
    public LabOrder collectSample(Integer hospitalId,Integer orderId,SampleRequest request){
        LabOrder o=getOwned(hospitalId,orderId); requireStatus(o,"ORDERED","Sample can only be collected for an ordered test");
        if(request==null || request.sampleId()==null || request.sampleId().isBlank()) throw new IllegalArgumentException("Sample ID is required");
        o.setSampleId(request.sampleId().trim()); o.setSpecimenType(request.specimenType()); o.setCollectedBy(request.collectedBy()); o.setCollectedAt(LocalDateTime.now()); o.setSampleStatus("COLLECTED"); o.setStatus("SAMPLE_COLLECTED"); return orders.save(o);
    }
    @Transactional
    public LabOrder startProcessing(Integer hospitalId,Integer orderId,String processedBy){
        LabOrder o=getOwned(hospitalId,orderId); requireStatus(o,"SAMPLE_COLLECTED","Only collected samples can enter processing");
        o.setProcessedBy(processedBy); o.setProcessedAt(LocalDateTime.now()); o.setSampleStatus("PROCESSING"); o.setStatus("PROCESSING"); return orders.save(o);
    }
    @Transactional
    public LabReport finalizeReport(Integer hospitalId,Integer orderId,ReportRequest request){
        LabOrder order=getOwned(hospitalId,orderId);
        if(!"PROCESSING".equals(order.getStatus()) && !"SAMPLE_COLLECTED".equals(order.getStatus())) throw new IllegalArgumentException("Lab order must be in processing before finalization");
        if(request==null || request.resultSummary()==null || request.resultSummary().isBlank()) throw new IllegalArgumentException("Result summary is required");
        LabReport report=reports.findByLabOrderId(orderId).orElseGet(LabReport::new);
        report.setHospitalId(hospitalId); report.setLabOrderId(orderId); report.setPatientId(order.getPatientId()); report.setResultSummary(request.resultSummary()); report.setReportText(request.reportText()); report.setStatus("FINAL");
        LabReport saved=reports.save(report); order.setStatus("COMPLETED"); order.setSampleStatus("COMPLETED"); orders.save(order); billing.addLabCharge(hospitalId,order.getPatientId(),order.getAppointmentId(),order.getTestPrice());
        notifications.info(hospitalId,order.getPatientId(),"DOCTOR","LAB_RESULT_READY","Lab result ready","Final result is available for lab order #"+orderId);
        return saved;
    }
    private LabOrder getOwned(Integer hospitalId,Integer id){LabOrder o=orders.findById(id).orElseThrow(()->new IllegalArgumentException("Lab order not found")); if(!hospitalId.equals(o.getHospitalId())) throw new IllegalArgumentException("Not authorized"); return o;}
    private void requireStatus(LabOrder o,String expected,String message){if(!expected.equals(o.getStatus())) throw new IllegalArgumentException(message);}
    public record SampleRequest(String sampleId,String specimenType,String collectedBy){}
    public record ReportRequest(String resultSummary,String reportText){}
}
