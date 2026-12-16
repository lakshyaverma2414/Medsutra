package com.medsutra.pharmacy;
import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="medicine",uniqueConstraints=@UniqueConstraint(columnNames={"hospitalId","name"})) @Getter @Setter @NoArgsConstructor public class Medicine { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; String name; String strength; String unit; Integer stock=0; Integer reorderLevel=10; java.math.BigDecimal unitPrice=java.math.BigDecimal.ZERO; LocalDate expiryDate; String supplier; }
