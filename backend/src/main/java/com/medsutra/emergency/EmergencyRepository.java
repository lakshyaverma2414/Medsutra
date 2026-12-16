package com.medsutra.emergency;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface EmergencyRepository extends JpaRepository<Emergency,Integer> {
 List<Emergency> findByCreatedById(Integer hospitalId);
 List<Emergency> findAllByOrderByCreatedAtDesc();
 Optional<Emergency> findByIdAndAcceptedById(Integer id,Integer hospitalId);
 Optional<Emergency> findByIdAndCreatedById(Integer id,Integer hospitalId);
}
