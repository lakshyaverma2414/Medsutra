package com.medsutra.hospital;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface HospitalRepository extends JpaRepository<Hospital, Integer> {Optional<Hospital> findByEmail(String email);
}
