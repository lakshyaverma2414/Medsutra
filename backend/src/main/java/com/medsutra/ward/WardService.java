package com.medsutra.ward;

import com.medsutra.patient.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WardService {
    private final WardRepository wards; private final BedRepository beds; private final AdmissionRepository admissions; private final PatientRepository patients;
    public WardService(WardRepository wards,BedRepository beds,AdmissionRepository admissions,PatientRepository patients){this.wards=wards;this.beds=beds;this.admissions=admissions;this.patients=patients;}

    @Transactional
    public Admission admit(Integer hospitalId,Admission admission){
        if(admission.getPatientId()==null||admission.getBedId()==null) throw new IllegalArgumentException("Patient and bed are required");
        if(!patients.findByIdAndHospitalId(admission.getPatientId(),hospitalId).isPresent()) throw new IllegalArgumentException("Patient does not belong to this hospital");
        Bed bed=beds.findById(admission.getBedId()).orElseThrow(() -> new IllegalArgumentException("Bed not found"));
        if(!hospitalId.equals(bed.getHospitalId())) throw new IllegalArgumentException("Bed does not belong to this hospital");
        if(!"AVAILABLE".equals(bed.getStatus())) throw new IllegalArgumentException("Bed is not available");
        if(bed.getWardId()!=null && !wards.findById(bed.getWardId()).map(w -> hospitalId.equals(w.getHospitalId())).orElse(false)) throw new IllegalArgumentException("Invalid ward for bed");
        if(admissions.existsByHospitalIdAndPatientIdAndStatus(hospitalId,admission.getPatientId(),"ADMITTED")) throw new IllegalArgumentException("Patient is already admitted");
        bed.setStatus("OCCUPIED"); bed.setPatientId(admission.getPatientId()); beds.save(bed);
        admission.setId(null); admission.setHospitalId(hospitalId); admission.setStatus("ADMITTED"); return admissions.save(admission);
    }

    @Transactional
    public Admission discharge(Integer hospitalId,Integer id,String summary){
        Admission ad=admissions.findById(id).orElseThrow(() -> new IllegalArgumentException("Admission not found"));
        if(!hospitalId.equals(ad.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if("DISCHARGED".equals(ad.getStatus())) return ad;
        ad.setStatus("DISCHARGED"); ad.setDischargedAt(java.time.LocalDateTime.now()); ad.setDischargeSummary(summary);
        if(ad.getBedId()!=null){Bed bed=beds.findById(ad.getBedId()).orElse(null);if(bed!=null && hospitalId.equals(bed.getHospitalId())){bed.setStatus("AVAILABLE");bed.setPatientId(null);beds.save(bed);}}
        return admissions.save(ad);
    }
}
