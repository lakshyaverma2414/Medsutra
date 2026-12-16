package com.medsutra.appointment;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;

@Entity
@Table(name="doctor_schedule", uniqueConstraints=@UniqueConstraint(columnNames={"hospital_id","doctor_id","day_of_week","start_time","end_time"}))
@Getter @Setter @NoArgsConstructor
public class DoctorSchedule {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    @Column(name="hospital_id", nullable=false) private Integer hospitalId;
    @Column(name="doctor_id", nullable=false) private Integer doctorId;
    @Enumerated(EnumType.STRING) @Column(name="day_of_week", nullable=false) private DayOfWeek dayOfWeek;
    @Column(name="start_time", nullable=false) private LocalTime startTime;
    @Column(name="end_time", nullable=false) private LocalTime endTime;
    private Integer slotMinutes = 30;
    private Boolean active = true;
}
