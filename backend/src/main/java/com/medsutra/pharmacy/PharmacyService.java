package com.medsutra.pharmacy;

import com.medsutra.billing.BillingService;
import com.medsutra.medical.Prescription;
import com.medsutra.medical.PrescriptionMedicine;
import com.medsutra.medical.PrescriptionMedicineRepository;
import com.medsutra.medical.PrescriptionRepository;
import org.springframework.stereotype.Service;
import com.medsutra.notification.NotificationService;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service
public class PharmacyService {
    private final MedicineRepository medicines; private final PrescriptionRepository prescriptions;
    private final PrescriptionMedicineRepository prescriptionItems; private final BillingService billing; private final NotificationService notifications;
    public PharmacyService(MedicineRepository medicines, PrescriptionRepository prescriptions, PrescriptionMedicineRepository prescriptionItems, BillingService billing, NotificationService notifications){this.medicines=medicines;this.prescriptions=prescriptions;this.prescriptionItems=prescriptionItems;this.billing=billing;this.notifications=notifications;}

    @Transactional
    public DispenseResult dispense(Integer hospitalId,Integer prescriptionId,List<DispenseItem> items){
        Prescription p=prescriptions.findById(prescriptionId).orElseThrow(()->new IllegalArgumentException("Prescription not found"));
        if(!hospitalId.equals(p.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if(items==null||items.isEmpty()) throw new IllegalArgumentException("At least one medicine is required");
        BigDecimal total=BigDecimal.ZERO;
        for(DispenseItem item:items){
            if(item.medicineId()==null||item.quantity()==null||item.quantity()<=0) throw new IllegalArgumentException("Medicine and positive quantity are required");
            PrescriptionMedicine prescribed=prescriptionItems.findByPrescriptionIdAndMedicineId(prescriptionId,item.medicineId()).orElseThrow(()->new IllegalArgumentException("Medicine is not prescribed: "+item.medicineId()));
            int already=prescribed.getDispensedQuantity()==null?0:prescribed.getDispensedQuantity();
            int prescribedQty=prescribed.getQuantity()==null?0:prescribed.getQuantity();
            if(already+item.quantity()>prescribedQty) throw new IllegalArgumentException("Dispensed quantity exceeds prescription for medicine "+item.medicineId());
            Medicine m=medicines.findById(item.medicineId()).orElseThrow(()->new IllegalArgumentException("Medicine not found: "+item.medicineId()));
            if(!hospitalId.equals(m.getHospitalId())) throw new IllegalArgumentException("Medicine does not belong to this hospital");
            if(m.getExpiryDate()!=null && m.getExpiryDate().isBefore(java.time.LocalDate.now())) throw new IllegalArgumentException("Medicine is expired: "+m.getName());
            if(m.getStock()==null||m.getStock()<item.quantity()) throw new IllegalArgumentException("Insufficient stock for "+m.getName());
            m.setStock(m.getStock()-item.quantity()); medicines.save(m);
            prescribed.setDispensedQuantity(already+item.quantity()); prescriptionItems.save(prescribed);
            total=total.add((m.getUnitPrice()==null?BigDecimal.ZERO:m.getUnitPrice()).multiply(BigDecimal.valueOf(item.quantity())));
        }
        billing.addMedicineCharge(hospitalId,p.getPatientId(),p.getAppointmentId(),total);
        notifications.info(hospitalId,p.getPatientId(),"BILLING_STAFF","MEDICINE_DISPENSED","Medicine dispensed","Prescription #"+prescriptionId+" was dispensed; billing updated.");
        return new DispenseResult(prescriptionId,total,items);
    }
    public record DispenseItem(Integer medicineId,Integer quantity){}
    public record DispenseResult(Integer prescriptionId,BigDecimal total,List<DispenseItem> items){}
}
