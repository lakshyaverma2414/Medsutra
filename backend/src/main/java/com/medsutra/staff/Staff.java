package com.medsutra.staff;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name="hospital_staff", uniqueConstraints=@UniqueConstraint(name="uk_staff_email", columnNames="email"))
@Getter @Setter @NoArgsConstructor
public class Staff {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Integer id;
    private Integer hospitalId;
    private String name;
    private String email;
    private String phone;
    private String department;
    private String role;
    private String password;
    private boolean active = true;
    private LocalDateTime createdAt = LocalDateTime.now();
}
