package com.medsutra.hospital;
import jakarta.persistence.*; import com.fasterxml.jackson.annotation.JsonIgnore; import lombok.*; import java.time.*; import java.util.*;
@Entity @Table(name="Hospital") @Getter @Setter @NoArgsConstructor
public class Hospital { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Integer id; @Column(nullable=false) private String name; @Column(nullable=false) private String phone; @Column(nullable=false,unique=true) private String email; @JsonIgnore @Column(nullable=false) private String password; private String address; private Double lat; private Double lng; @Column(nullable=false) private String status="ACTIVE"; private LocalDateTime createdAt=LocalDateTime.now(); }
