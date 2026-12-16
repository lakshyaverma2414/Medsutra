package com.medsutra.patient;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name="patient_account") @Getter @Setter @NoArgsConstructor
public class PatientAccount {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    @Column(nullable=false, unique=true) String email;
    @Column(nullable=false) String password;
    @Column(nullable=false) Integer patientId;
    @Column(nullable=false) Integer hospitalId;
    boolean active = true;
}
