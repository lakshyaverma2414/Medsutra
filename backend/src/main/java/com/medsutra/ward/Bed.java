package com.medsutra.ward;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="bed",uniqueConstraints=@UniqueConstraint(columnNames={"hospitalId","bedNumber"})) @Getter @Setter @NoArgsConstructor public class Bed { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id; Integer hospitalId; Integer wardId; String bedNumber; String status="AVAILABLE"; Integer patientId; }
