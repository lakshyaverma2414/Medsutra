package com.medsutra.billing;

import jakarta.persistence.*;
import lombok.*;
import java.math.*;
import java.time.*;
import java.util.*;

@Entity @Table(name="bill") @Getter @Setter @NoArgsConstructor
public class Bill {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
    @Column(unique=true) String invoiceNumber;
    Integer hospitalId;
    Integer patientId;
    Integer appointmentId;
    Integer admissionId;
    BigDecimal consultationAmount=BigDecimal.ZERO;
    BigDecimal roomAmount=BigDecimal.ZERO;
    BigDecimal labAmount=BigDecimal.ZERO;
    BigDecimal medicineAmount=BigDecimal.ZERO;
    BigDecimal otherAmount=BigDecimal.ZERO;
    BigDecimal subtotal=BigDecimal.ZERO;
    BigDecimal discount=BigDecimal.ZERO;
    BigDecimal taxAmount=BigDecimal.ZERO;
    BigDecimal total=BigDecimal.ZERO;
    BigDecimal paidAmount=BigDecimal.ZERO;
    BigDecimal balanceDue=BigDecimal.ZERO;
    String paymentStatus="PENDING";
    LocalDate dueDate;
    LocalDateTime createdAt=LocalDateTime.now();

    @OneToMany(fetch=FetchType.EAGER, cascade=CascadeType.ALL)
    @JoinColumn(name="billId", referencedColumnName="id", insertable=false, updatable=false)
    private List<BillLineItem> lineItems = new ArrayList<>();
}
