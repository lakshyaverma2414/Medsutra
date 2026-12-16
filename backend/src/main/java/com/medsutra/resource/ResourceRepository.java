package com.medsutra.resource;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ResourceRepository extends JpaRepository<Resource, Integer> {List<Resource> findByHospitalId(Integer hospitalId); Optional<Resource> findByHospitalIdAndName(Integer hospitalId,String name);
}
