package com.medsutra.billing;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Integer> {
    List<Payment> findByBillIdOrderByPaidAtDesc(Integer billId);
    Optional<Payment> findByIdAndBillId(Integer id, Integer billId);
}
