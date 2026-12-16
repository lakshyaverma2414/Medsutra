package com.medsutra.bloodbank;

import jakarta.persistence.*;
import lombok.*;
import java.time.*;

@Entity @Table(name="blood_inventory_batch") @Getter @Setter @NoArgsConstructor
public class BloodInventoryBatch {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Integer id;
 Integer hospitalId;
 String bloodGroup;
 Integer units;
 Integer reservedUnits=0;
 Integer issuedUnits=0;
 LocalDate collectionDate;
 LocalDate expiryDate;
 String source="HOSPITAL_STOCK";
 String status="AVAILABLE";
 LocalDateTime createdAt=LocalDateTime.now();
 public int available(){return Math.max(0,(units==null?0:units)-(reservedUnits==null?0:reservedUnits)-(issuedUnits==null?0:issuedUnits));}
}
