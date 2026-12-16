package com.medsutra.ward;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface InpatientNoteRepository extends JpaRepository<InpatientNote,Integer> {
    List<InpatientNote> findByHospitalIdAndAdmissionIdOrderByCreatedAtDesc(Integer hospitalId,Integer admissionId); List<InpatientNote> findByHospitalIdAndPatientIdOrderByCreatedAtDesc(Integer hospitalId,Integer patientId);
}
