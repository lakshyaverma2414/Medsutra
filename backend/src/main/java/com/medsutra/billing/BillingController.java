package com.medsutra.billing;
import org.springframework.security.access.prepost.PreAuthorize;

import com.medsutra.common.AuthUtil;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@RestController @RequestMapping("/billing")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','BILLING_STAFF')")
public class BillingController {
    private final BillRepository bills; private final BillLineItemRepository lineItems; private final PaymentRepository payments; private final AuthUtil auth; private final BillingService service;
    public BillingController(BillRepository bills,BillLineItemRepository lineItems,PaymentRepository payments,AuthUtil auth,BillingService service){this.bills=bills;this.lineItems=lineItems;this.payments=payments;this.auth=auth;this.service=service;}
    @GetMapping public List<Bill> all(Authentication x){return bills.findByHospitalIdOrderByCreatedAtDesc(auth.hospitalId(x));}
    @GetMapping("/{id}") public Map<String,Object> get(Authentication x,@PathVariable Integer id){Bill b=getOwned(x,id);service.recalculate(b);return detail(b);}
    @PostMapping public Bill create(Authentication x,@RequestBody Bill b){return service.createInvoice(auth.hospitalId(x),b);}
    @PatchMapping("/{id}") public Bill update(Authentication x,@PathVariable Integer id,@RequestBody Map<String,String> body){Bill b=getOwned(x,id);BigDecimal discount=body.get("discount")==null?b.getDiscount():new BigDecimal(body.get("discount"));BigDecimal tax=body.get("taxAmount")==null?b.getTaxAmount():new BigDecimal(body.get("taxAmount"));LocalDate due=body.get("dueDate")==null?b.getDueDate():LocalDate.parse(body.get("dueDate"));return service.updateInvoice(auth.hospitalId(x),id,discount,tax,due);}
    @PostMapping("/{id}/payments") public Bill pay(Authentication x,@PathVariable Integer id,@RequestBody Payment payment){return service.addPayment(auth.hospitalId(x),id,payment);}
    @GetMapping("/{id}/payments") public List<Payment> paymentHistory(Authentication x,@PathVariable Integer id){getOwned(x,id);return payments.findByBillIdOrderByPaidAtDesc(id);}
    @GetMapping("/{id}/items") public List<BillLineItem> items(Authentication x,@PathVariable Integer id){getOwned(x,id);return lineItems.findByBillIdOrderByIdAsc(id);}
    @PatchMapping("/{id}/payment") public Bill paymentStatus(Authentication x,@PathVariable Integer id,@RequestBody Map<String,String> body){Bill b=getOwned(x,id);String status=body.get("paymentStatus");if(!Set.of("PENDING","PARTIALLY_PAID","PAID","REFUNDED").contains(status))throw new IllegalArgumentException("Invalid payment status");b.setPaymentStatus(status);return bills.save(b);}
    @GetMapping("/patient/{patientId}") public List<Bill> patient(Authentication x,@PathVariable Integer patientId){return bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(auth.hospitalId(x),patientId);}
    private Bill getOwned(Authentication x,Integer id){Bill b=bills.findById(id).orElseThrow(()->new IllegalArgumentException("Bill not found"));if(!auth.hospitalId(x).equals(b.getHospitalId()))throw new IllegalArgumentException("Not authorized");return b;}
    private Map<String,Object> detail(Bill b){Map<String,Object> m=new LinkedHashMap<>();m.put("bill",b);m.put("items",lineItems.findByBillIdOrderByIdAsc(b.getId()));m.put("payments",payments.findByBillIdOrderByPaidAtDesc(b.getId()));return m;}
}
