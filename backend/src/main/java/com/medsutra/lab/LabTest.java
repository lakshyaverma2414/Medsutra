package com.medsutra.lab;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity @Table(name="lab_test") @Getter @Setter @NoArgsConstructor
public class LabTest {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    Integer hospitalId;
    String testCode;
    String testName;
    String specimenType;
    String referenceRange;
    String unit;
    BigDecimal price = BigDecimal.ZERO;
    Boolean active = true;
}
