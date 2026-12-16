package com.medsutra.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface BillLineItemRepository extends JpaRepository<BillLineItem, Integer> {
    List<BillLineItem> findByBillIdOrderByIdAsc(Integer billId);
}
