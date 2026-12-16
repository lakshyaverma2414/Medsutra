package com.medsutra.emergency;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;
import java.util.Map;

@Entity
@Table(name = "hospital_user_emergency")
@Getter
@Setter
@NoArgsConstructor
public class HospitalUserEmergency {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Integer id;

    String emergencyType;
    String description;
    Integer patientAge;
    String patientName;
    String patientGender;
    String bloodGroup;
    String allergies;
    String medicalHistory;
    String consciousness;
    String breathingStatus;

    String severity;
    String recommendedSpecialization;
    @Column(length = 1000)
    String triageSummary;

    Double userLat;
    Double userLng;
    Integer hospitalId;
    String hospitalName;
    String hospitalPhone;
    String hospitalEmail;
    String hospitalAddress;
    Double hospitalLat;
    Double hospitalLng;
    Integer ambulanceId;
    String emergencyStatus;
    Boolean active = true;
    String lastUpdatedByType;
    String lastUpdatedById;
    LocalDateTime createdAt = LocalDateTime.now();
    LocalDateTime updatedAt = LocalDateTime.now();

    @Transient
    Map<String, Object> hospital;
    @Transient
    Map<String, Object> ambulance;
    @Transient
    Map<String, Object> triage;

    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }
}
