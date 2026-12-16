package com.medsutra.nursing;
import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface CareTaskRepository extends JpaRepository<CareTask,Integer>{List<CareTask> findByHospitalIdAndAdmissionIdOrderByDueAtAsc(Integer hospitalId,Integer admissionId);}
