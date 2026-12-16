package com.medsutra.transfer;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface PatientTransferRepository extends JpaRepository<PatientTransfer, Integer> {List<PatientTransfer> findAllByOrderByCreatedAtDesc();
}
