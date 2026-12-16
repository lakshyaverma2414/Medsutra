package com.medsutra.patient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PatientAccountRepository extends JpaRepository<PatientAccount,Integer> {
    Optional<PatientAccount> findByEmailIgnoreCase(String email);
    Optional<PatientAccount> findByPatientId(Integer patientId);
}
