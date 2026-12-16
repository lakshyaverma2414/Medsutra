package com.medsutra.lab;
import org.springframework.security.access.prepost.PreAuthorize;
import com.medsutra.common.AuthUtil;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.*;
@RestController @RequestMapping("/lab")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','LAB_TECHNICIAN')")
public class LabController {
 private final LabOrderRepository orders; private final LabReportRepository reports; private final LabTestRepository tests; private final AuthUtil auth; private final LabService service;
 public LabController(LabOrderRepository orders,LabReportRepository reports,LabTestRepository tests,AuthUtil auth,LabService service){this.orders=orders;this.reports=reports;this.tests=tests;this.auth=auth;this.service=service;}
 @GetMapping("/orders") public List<LabOrder> orders(Authentication x){return orders.findByHospitalIdOrderByOrderedAtDesc(auth.hospitalId(x));}
 @GetMapping("/orders/patient/{patientId}") public List<LabOrder> patientOrders(Authentication x,@PathVariable Integer patientId){return orders.findByHospitalIdAndPatientIdOrderByOrderedAtDesc(auth.hospitalId(x),patientId);}
 @PostMapping("/orders") public LabOrder order(Authentication x,@RequestBody LabOrder o){o.setId(null);o.setHospitalId(auth.hospitalId(x)); if(o.getTestCode()!=null){tests.findByHospitalIdAndTestCode(o.getHospitalId(),o.getTestCode()).ifPresent(t->{o.setTestName(t.getTestName());o.setSpecimenType(t.getSpecimenType());if(o.getTestPrice()==null||o.getTestPrice().compareTo(BigDecimal.ZERO)==0)o.setTestPrice(t.getPrice());});} if(o.getTestPrice()==null)o.setTestPrice(BigDecimal.ZERO);if(o.getStatus()==null)o.setStatus("ORDERED");if(o.getSampleStatus()==null)o.setSampleStatus("PENDING");return orders.save(o);}
 @GetMapping("/tests") public List<LabTest> tests(Authentication x){return tests.findByHospitalIdAndActiveTrueOrderByTestNameAsc(auth.hospitalId(x));}
 @PostMapping("/tests") public LabTest createTest(Authentication x,@RequestBody LabTest t){t.setId(null);t.setHospitalId(auth.hospitalId(x));if(t.getPrice()==null)t.setPrice(BigDecimal.ZERO);if(t.getActive()==null)t.setActive(true);return tests.save(t);}
 @PostMapping("/orders/{id}/collect") public LabOrder collect(Authentication x,@PathVariable Integer id,@RequestBody LabService.SampleRequest r){return service.collectSample(auth.hospitalId(x),id,r);}
 @PostMapping("/orders/{id}/process") public LabOrder process(Authentication x,@PathVariable Integer id,@RequestParam(required=false) String processedBy){return service.startProcessing(auth.hospitalId(x),id,processedBy);}
 @PostMapping("/orders/{id}/report") public LabReport finalizeReport(Authentication x,@PathVariable Integer id,@RequestBody LabService.ReportRequest r){return service.finalizeReport(auth.hospitalId(x),id,r);}
 @GetMapping("/reports/patient/{patientId}") public List<LabReport> reports(Authentication x,@PathVariable Integer patientId){return reports.findByHospitalIdAndPatientIdOrderByReportedAtDesc(auth.hospitalId(x),patientId);}
}
