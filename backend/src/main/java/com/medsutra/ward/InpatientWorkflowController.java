package com.medsutra.ward;
import org.springframework.security.access.prepost.PreAuthorize;

import com.medsutra.common.AuthUtil;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/inpatient")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','EMERGENCY_COORDINATOR')")
public class InpatientWorkflowController {
    private final AuthUtil auth; private final InpatientWorkflowService service; private final InpatientNoteRepository notes; private final DischargeDocumentRepository dischargeDocuments;
    public InpatientWorkflowController(AuthUtil auth,InpatientWorkflowService service,InpatientNoteRepository notes,DischargeDocumentRepository dischargeDocuments){this.auth=auth;this.service=service;this.notes=notes;this.dischargeDocuments=dischargeDocuments;}
    @GetMapping("/admissions/{id}/notes") public List<InpatientNote> notes(Authentication x,@PathVariable Integer id){return notes.findByHospitalIdAndAdmissionIdOrderByCreatedAtDesc(auth.hospitalId(x),id);}
    @PostMapping("/admissions/{id}/notes") public InpatientNote addNote(Authentication x,@PathVariable Integer id,@RequestBody InpatientNote n){return service.addNote(auth.hospitalId(x),id,n);}
    @GetMapping("/admissions/{id}/discharge-readiness") public DischargeReadiness readiness(Authentication x,@PathVariable Integer id){return service.readiness(auth.hospitalId(x),id);}
    @PostMapping("/admissions/{id}/discharge") public InpatientWorkflowService.DischargeResult discharge(Authentication x,@PathVariable Integer id,@RequestBody InpatientWorkflowService.DischargeRequest r){return service.discharge(auth.hospitalId(x),id,r);}
    @GetMapping("/admissions/{id}/discharge-document") public DischargeDocument document(Authentication x,@PathVariable Integer id){return dischargeDocuments.findFirstByHospitalIdAndAdmissionIdOrderByGeneratedAtDesc(auth.hospitalId(x),id).orElseThrow(() -> new IllegalArgumentException("Discharge document not found"));}
}
