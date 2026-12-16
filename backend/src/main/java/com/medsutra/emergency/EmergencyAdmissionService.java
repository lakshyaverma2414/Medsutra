package com.medsutra.emergency;

import com.medsutra.ward.Admission;
import com.medsutra.notification.NotificationService;
import com.medsutra.ward.AdmissionRepository;
import com.medsutra.ward.WardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmergencyAdmissionService {
    private final EmergencyRepository emergencies;
    private final AdmissionRepository admissions;
    private final WardService wards;
    private final NotificationService notifications;

    public EmergencyAdmissionService(EmergencyRepository emergencies, AdmissionRepository admissions, WardService wards, NotificationService notifications) {
        this.emergencies=emergencies; this.admissions=admissions; this.wards=wards; this.notifications=notifications;
    }

    @Transactional
    public Admission admit(Integer hospitalId,Integer emergencyId,EmergencyAdmissionRequest request) {
        Emergency e=emergencies.findByIdAndAcceptedById(emergencyId,hospitalId)
                .orElseThrow(() -> new IllegalArgumentException("Emergency is not accepted by this hospital"));
        if(!java.util.Set.of("ACCEPTED","AMBULANCE_DISPATCHED","PATIENT_ARRIVED").contains(e.getStatus())) throw new IllegalArgumentException("Emergency cannot be admitted in its current state");
        if(request==null || request.patientId()==null || request.bedId()==null) throw new IllegalArgumentException("Patient and bed are required");
        if(admissions.findFirstByHospitalIdAndEmergencyIdOrderByAdmittedAtDesc(hospitalId,emergencyId).isPresent()) throw new IllegalArgumentException("Emergency is already admitted");

        Admission ad=new Admission();
        ad.setPatientId(request.patientId()); ad.setBedId(request.bedId()); ad.setAdmissionType("EMERGENCY"); ad.setEmergencyId(emergencyId);
        ad.setDiagnosis(request.diagnosis()); ad.setTreatmentSummary(request.initialTreatmentSummary());
        Admission saved=wards.admit(hospitalId,ad);
        e.setPatientId(saved.getPatientId()); e.setAdmissionId(saved.getId()); e.setStatus("ADMITTED"); emergencies.save(e);
        notifications.critical(hospitalId,saved.getPatientId(),"NURSE","PATIENT_ADMITTED","Emergency patient admitted","Patient #"+saved.getPatientId()+" admitted to bed #"+saved.getBedId());
        notifications.info(hospitalId,saved.getPatientId(),"DOCTOR","PATIENT_ADMITTED","Emergency admission","Patient #"+saved.getPatientId()+" has been admitted from emergency.");
        return saved;
    }

    public record EmergencyAdmissionRequest(Integer patientId,Integer bedId,String diagnosis,String initialTreatmentSummary) {}
}
