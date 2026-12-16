package com.medsutra.ward;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface WardRepository extends JpaRepository<Ward, Integer> {List<Ward> findByHospitalId(Integer hospitalId);
}
