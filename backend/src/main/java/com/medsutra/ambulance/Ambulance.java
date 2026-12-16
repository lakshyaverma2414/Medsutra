package com.medsutra.ambulance;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name="ambulance", uniqueConstraints=@UniqueConstraint(columnNames={"hospitalId","registrationNumber"}), indexes={@Index(name="idx_ambulance_hospital_status",columnList="hospitalId,status"),@Index(name="idx_ambulance_emergency",columnList="emergencyId")})
@Getter @Setter @NoArgsConstructor
public class Ambulance {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    Integer hospitalId;
    String registrationNumber;
    String type;
    String driverName;
    String driverPhone;
    Double currentLat;
    Double currentLng;
    String status="AVAILABLE";
    Integer emergencyId;
    LocalDateTime dispatchedAt;
    LocalDateTime enRouteAt;
    LocalDateTime arrivedAt;
    LocalDateTime patientPickedUpAt;
    LocalDateTime hospitalArrivedAt;
}
