package com.medsutra.staff;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface StaffRepository extends JpaRepository<Staff,Integer> {
    Optional<Staff> findByEmail(String email);
    List<Staff> findByHospitalIdOrderByNameAsc(Integer hospitalId);
    Optional<Staff> findByIdAndHospitalId(Integer id,Integer hospitalId);
}
