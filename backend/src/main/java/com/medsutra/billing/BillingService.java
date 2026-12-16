package com.medsutra.billing;

import org.springframework.stereotype.Service;
import com.medsutra.notification.NotificationService;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class BillingService {
    private final BillRepository bills;
    private final BillLineItemRepository lineItems;
    private final PaymentRepository payments;
    private final NotificationService notifications;

    public BillingService(BillRepository bills, BillLineItemRepository lineItems, PaymentRepository payments, NotificationService notifications) {
        this.bills = bills; this.lineItems = lineItems; this.payments = payments; this.notifications = notifications;
    }

    @Transactional
    public Bill addConsultationCharge(Integer hospitalId, Integer patientId, Integer appointmentId, BigDecimal amount) {
        return addCharge(findOrCreate(hospitalId, patientId, appointmentId, null), "CONSULTATION", "Doctor consultation", amount);
    }

    @Transactional
    public Bill addLabCharge(Integer hospitalId, Integer patientId, Integer appointmentId, BigDecimal amount) {
        return addCharge(findOrCreate(hospitalId, patientId, appointmentId, null), "LAB", "Laboratory services", amount);
    }

    @Transactional
    public Bill addMedicineCharge(Integer hospitalId, Integer patientId, Integer appointmentId, BigDecimal amount) {
        return addCharge(findOrCreate(hospitalId, patientId, appointmentId, null), "MEDICINE", "Pharmacy medicines", amount);
    }

    @Transactional
    public Bill addOtherCharge(Integer hospitalId, Integer patientId, Integer appointmentId, BigDecimal amount, String description) {
        return addCharge(findOrCreate(hospitalId, patientId, appointmentId, null), "OTHER", description == null ? "Other hospital service" : description, amount);
    }

    @Transactional
    public Bill addRoomCharge(Integer hospitalId, Integer patientId, Integer admissionId, BigDecimal amount) {
        Bill bill = bills.findFirstByHospitalIdAndPatientIdAndAdmissionIdOrderByCreatedAtDesc(hospitalId, patientId, admissionId)
                .orElseGet(() -> newBill(hospitalId, patientId, null, admissionId));
        return addCharge(bill, "ROOM", "Inpatient room/bed charges", amount);
    }

    private Bill addCharge(Bill bill, String category, String description, BigDecimal amount) {
        BigDecimal safe = nvl(amount);
        if (safe.signum() < 0) throw new IllegalArgumentException("Charge cannot be negative");
        if (safe.signum() > 0) {
            BillLineItem item = new BillLineItem();
            item.setBillId(saveBill(bill).getId());
            item.setCategory(category); item.setDescription(description);
            item.setQuantity(BigDecimal.ONE); item.setUnitPrice(safe); item.setAmount(safe);
            lineItems.save(item);
        }
        recalculate(bill);
        return bills.save(bill);
    }

    public Bill findOrCreate(Integer hospitalId, Integer patientId, Integer appointmentId) {
        return findOrCreate(hospitalId, patientId, appointmentId, null);
    }

    private Bill findOrCreate(Integer hospitalId, Integer patientId, Integer appointmentId, Integer admissionId) {
        if (appointmentId != null) return bills.findFirstByHospitalIdAndPatientIdAndAppointmentIdOrderByCreatedAtDesc(hospitalId, patientId, appointmentId)
                .orElseGet(() -> newBill(hospitalId, patientId, appointmentId, admissionId));
        if (admissionId != null) return bills.findFirstByHospitalIdAndPatientIdAndAdmissionIdOrderByCreatedAtDesc(hospitalId, patientId, admissionId)
                .orElseGet(() -> newBill(hospitalId, patientId, appointmentId, admissionId));
        return newBill(hospitalId, patientId, appointmentId, admissionId);
    }

    private Bill newBill(Integer hospitalId, Integer patientId, Integer appointmentId, Integer admissionId) {
        Bill b = new Bill(); b.setHospitalId(hospitalId); b.setPatientId(patientId); b.setAppointmentId(appointmentId); b.setAdmissionId(admissionId);
        b.setInvoiceNumber("INV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        b.setDueDate(LocalDate.now());
        return bills.save(b);
    }

    private Bill saveBill(Bill b) { return b.getId() == null ? bills.save(b) : b; }

    @Transactional
    public Bill createInvoice(Integer hospitalId, Bill request) {
        request.setId(null); request.setHospitalId(hospitalId);
        request.setInvoiceNumber("INV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase());
        if(request.getDueDate()==null) request.setDueDate(LocalDate.now());
        return bills.save(request);
    }

    @Transactional
    public Bill recalculate(Bill b) {
        List<BillLineItem> items = b.getId() == null ? List.of() : lineItems.findByBillIdOrderByIdAsc(b.getId());
        BigDecimal consultation=BigDecimal.ZERO, room=BigDecimal.ZERO, lab=BigDecimal.ZERO, medicine=BigDecimal.ZERO, other=BigDecimal.ZERO;
        for (BillLineItem i : items) {
            BigDecimal a=nvl(i.getAmount());
            switch (String.valueOf(i.getCategory()).toUpperCase()) {
                case "CONSULTATION" -> consultation=consultation.add(a);
                case "ROOM" -> room=room.add(a);
                case "LAB" -> lab=lab.add(a);
                case "MEDICINE" -> medicine=medicine.add(a);
                default -> other=other.add(a);
            }
        }
        b.setConsultationAmount(consultation); b.setRoomAmount(room); b.setLabAmount(lab); b.setMedicineAmount(medicine); b.setOtherAmount(other);
        BigDecimal subtotal=sum(consultation, room, lab, medicine, other);
        b.setSubtotal(subtotal);
        BigDecimal total=subtotal.subtract(nvl(b.getDiscount())).add(nvl(b.getTaxAmount())).max(BigDecimal.ZERO);
        b.setTotal(total);
        BigDecimal paid=payments.findByBillIdOrderByPaidAtDesc(b.getId()==null ? -1 : b.getId()).stream().map(Payment::getAmount).map(BillingService::nvl).reduce(BigDecimal.ZERO, BigDecimal::add);
        b.setPaidAmount(paid); b.setBalanceDue(total.subtract(paid).max(BigDecimal.ZERO));
        if (paid.signum()==0) b.setPaymentStatus("PENDING"); else if (paid.compareTo(total)>=0 && total.signum()>0) b.setPaymentStatus("PAID"); else b.setPaymentStatus("PARTIALLY_PAID");
        return b;
    }

    @Transactional
    public Bill addPayment(Integer hospitalId, Integer billId, Payment request) {
        Bill b=bills.findById(billId).orElseThrow(() -> new IllegalArgumentException("Bill not found"));
        if(!hospitalId.equals(b.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        BigDecimal amount=nvl(request.getAmount()); if(amount.signum()<=0) throw new IllegalArgumentException("Payment amount must be positive");
        recalculate(b);
        if(amount.compareTo(nvl(b.getBalanceDue()))>0) throw new IllegalArgumentException("Payment exceeds outstanding balance");
        request.setId(null); request.setBillId(billId); request.setPaidAt(java.time.LocalDateTime.now()); payments.save(request);
        recalculate(b);
        Bill saved=bills.save(b);
        notifications.info(hospitalId,b.getPatientId(),"BILLING_STAFF","PAYMENT_RECEIVED","Payment received","Payment of ₹"+amount+" recorded for invoice "+b.getInvoiceNumber()+". Balance ₹"+b.getBalanceDue());
        return saved;
    }

    @Transactional
    public Bill updateInvoice(Integer hospitalId, Integer billId, BigDecimal discount, BigDecimal taxAmount, LocalDate dueDate) {
        Bill b=bills.findById(billId).orElseThrow(() -> new IllegalArgumentException("Bill not found"));
        if(!hospitalId.equals(b.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if(discount!=null && discount.signum()<0) throw new IllegalArgumentException("Discount cannot be negative");
        if(taxAmount!=null && taxAmount.signum()<0) throw new IllegalArgumentException("Tax cannot be negative");
        b.setDiscount(discount==null?BigDecimal.ZERO:discount); b.setTaxAmount(taxAmount==null?BigDecimal.ZERO:taxAmount); b.setDueDate(dueDate); recalculate(b); return bills.save(b);
    }

    private static BigDecimal nvl(BigDecimal v){return v==null?BigDecimal.ZERO:v;}
    private static BigDecimal sum(BigDecimal... values){BigDecimal t=BigDecimal.ZERO;for(BigDecimal v:values)t=t.add(nvl(v));return t;}
}
