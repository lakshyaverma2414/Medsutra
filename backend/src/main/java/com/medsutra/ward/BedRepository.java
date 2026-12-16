package com.medsutra.ward;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BedRepository extends JpaRepository<Bed, Integer> {List<Bed> findByHospitalId(Integer hospitalId);
}
