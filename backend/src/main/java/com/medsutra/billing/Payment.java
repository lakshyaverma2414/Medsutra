package com.medsutra.billing;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bill_payment")
@Getter @Setter @NoArgsConstructor
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    private Integer billId;
    private BigDecimal amount = BigDecimal.ZERO;
    private String paymentMethod;
    private String referenceNumber;
    private LocalDateTime paidAt = LocalDateTime.now();
    private String notes;
    private String receiptNumber;
}
