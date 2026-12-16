package com.medsutra.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.*;
import java.util.*;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, Integer> {

    List<DoctorSchedule> findByHospitalIdOrderByDoctorIdAscDayOfWeekAscStartTimeAsc(
            Integer hospitalId
    );

    List<DoctorSchedule> findByHospitalIdAndDoctorIdAndDayOfWeekAndActiveTrue(
            Integer hospitalId,
            Integer doctorId,
            DayOfWeek dayOfWeek
    );

    List<DoctorSchedule> findByHospitalIdAndDoctorId(
            Integer hospitalId,
            Integer doctorId
    );
}