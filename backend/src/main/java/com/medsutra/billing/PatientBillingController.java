package com.medsutra.billing;

import com.medsutra.common.AuthUtil;
import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/patient-portal/billing")
@PreAuthorize("hasRole('PATIENT')")
public class PatientBillingController {
    private final BillRepository bills;
    private final BillLineItemRepository lineItems;
    private final PaymentRepository payments;
    private final BillingService billing;
    private final PatientRepository patients;
    private final AuthUtil auth;

    public PatientBillingController(BillRepository bills, BillLineItemRepository lineItems,
                                    PaymentRepository payments, BillingService billing,
                                    PatientRepository patients, AuthUtil auth) {
        this.bills = bills; this.lineItems = lineItems; this.payments = payments;
        this.billing = billing; this.patients = patients; this.auth = auth;
    }

    @GetMapping
    public List<Bill> bills(Authentication authentication) {
        Integer patientId = verifiedPatient(authentication).getId();
        return bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(auth.hospitalId(authentication), patientId);
    }

    @GetMapping("/{billId}")
    public Map<String,Object> detail(Authentication authentication, @PathVariable Integer billId) {
        Bill bill = ownedBill(authentication, billId);
        billing.recalculate(bill);
        bills.save(bill);
        return detailMap(bill);
    }

    @PostMapping("/{billId}/payments")
    public Map<String,Object> pay(Authentication authentication, @PathVariable Integer billId,
                                  @RequestBody PaymentRequest request) {
        Bill bill = ownedBill(authentication, billId);
        if (bill.getPaymentStatus().equals("PAID")) throw new IllegalArgumentException("Invoice is already fully paid");
        if (request.amount() == null || request.amount().signum() <= 0) throw new IllegalArgumentException("Payment amount must be positive");
        if (request.amount().compareTo(bill.getBalanceDue()) > 0) throw new IllegalArgumentException("Payment exceeds outstanding balance");
        String method = request.paymentMethod() == null ? "ONLINE" : request.paymentMethod().trim().toUpperCase();
        if (!List.of("ONLINE","UPI","CARD","NET_BANKING").contains(method)) throw new IllegalArgumentException("Unsupported patient payment method");

        Payment payment = new Payment();
        payment.setAmount(request.amount());
        payment.setPaymentMethod(method);
        payment.setReferenceNumber(request.referenceNumber());
        payment.setNotes(request.notes());
        payment.setReceiptNumber("RCPT-" + System.currentTimeMillis());
        Bill saved = billing.addPayment(auth.hospitalId(authentication), billId, payment);
        Payment latest = payments.findByBillIdOrderByPaidAtDesc(billId).get(0);
        Map<String,Object> result = detailMap(saved);
        result.put("receipt", latest);
        return result;
    }

    @GetMapping("/{billId}/receipt/{paymentId}")
    public Map<String,Object> receipt(Authentication authentication, @PathVariable Integer billId, @PathVariable Integer paymentId) {
        Bill bill = ownedBill(authentication, billId);
        Payment payment = payments.findByIdAndBillId(paymentId, billId)
                .orElseThrow(() -> new IllegalArgumentException("Payment receipt not found"));
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("receiptNumber", payment.getReceiptNumber());
        result.put("invoiceNumber", bill.getInvoiceNumber());
        result.put("patientId", bill.getPatientId());
        result.put("amount", payment.getAmount());
        result.put("paymentMethod", payment.getPaymentMethod());
        result.put("referenceNumber", payment.getReferenceNumber());
        result.put("paidAt", payment.getPaidAt());
        result.put("balanceDue", bill.getBalanceDue());
        return result;
    }

    private Map<String,Object> detailMap(Bill bill) {
        Map<String,Object> result = new LinkedHashMap<>();
        result.put("bill", bill);
        result.put("items", lineItems.findByBillIdOrderByIdAsc(bill.getId()));
        result.put("payments", payments.findByBillIdOrderByPaidAtDesc(bill.getId()));
        return result;
    }

    private Patient verifiedPatient(Authentication authentication) {
        Patient patient = patients.findById(auth.patientId(authentication))
                .orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        if (!auth.hospitalId(authentication).equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        return patient;
    }

    private Bill ownedBill(Authentication authentication, Integer billId) {
        Bill bill = bills.findById(billId).orElseThrow(() -> new IllegalArgumentException("Bill not found"));
        Patient patient = verifiedPatient(authentication);
        if (!patient.getId().equals(bill.getPatientId()) || !patient.getHospitalId().equals(bill.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        billing.recalculate(bill);
        return bills.save(bill);
    }

    public record PaymentRequest(BigDecimal amount, String paymentMethod, String referenceNumber, String notes) {}
}
