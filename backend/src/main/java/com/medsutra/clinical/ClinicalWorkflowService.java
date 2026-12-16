package com.medsutra.clinical;

import java.util.List;
import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;
import com.medsutra.lab.LabOrder;
import com.medsutra.lab.LabOrderRepository;
import com.medsutra.medical.MedicalRecord;
import com.medsutra.medical.MedicalRecordRepository;
import com.medsutra.medical.Prescription;
import com.medsutra.medical.PrescriptionRepository;
import com.medsutra.patient.PatientRepository;
import com.medsutra.billing.BillingService;
import com.medsutra.medical.PrescriptionMedicine;
import com.medsutra.medical.PrescriptionMedicineRepository;
import com.medsutra.pharmacy.Medicine;
import com.medsutra.pharmacy.MedicineRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;

@Service
public class ClinicalWorkflowService {
    private final AppointmentRepository appointments;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final MedicalRecordRepository records;
    private final PrescriptionRepository prescriptions;
    private final LabOrderRepository labOrders;
    private final BillingService billing;
    private final PrescriptionMedicineRepository prescriptionItems;
    private final MedicineRepository medicines;
    private final ObjectMapper mapper;

    public ClinicalWorkflowService(AppointmentRepository appointments, PatientRepository patients,
                                   DoctorRepository doctors, MedicalRecordRepository records,
                                   PrescriptionRepository prescriptions, LabOrderRepository labOrders, BillingService billing, PrescriptionMedicineRepository prescriptionItems, MedicineRepository medicines, ObjectMapper mapper) {
        this.appointments=appointments; this.patients=patients; this.doctors=doctors;
        this.records=records; this.prescriptions=prescriptions; this.labOrders=labOrders; this.billing=billing; this.prescriptionItems=prescriptionItems; this.medicines=medicines; this.mapper=mapper;
    }

    @Transactional
    public ConsultationResult completeConsultation(Integer hospitalId, Integer appointmentId, ConsultationRequest request) {
        Appointment appointment=appointments.findById(appointmentId).orElseThrow(() -> new IllegalArgumentException("Appointment not found"));
        if (!hospitalId.equals(appointment.getHospitalId())) throw new IllegalArgumentException("Not authorized");
        if (!patients.findByIdAndHospitalId(appointment.getPatientId(), hospitalId).isPresent()) throw new IllegalArgumentException("Patient does not belong to this hospital");
        Doctor doctor=doctors.findById(appointment.getDoctorId()).orElseThrow(() -> new IllegalArgumentException("Doctor not found"));
        if (!hospitalId.equals(doctor.getHospitalId())) throw new IllegalArgumentException("Doctor does not belong to this hospital");
        if (request==null || request.diagnosis()==null || request.diagnosis().isBlank()) throw new IllegalArgumentException("Diagnosis is required");
        if ("CANCELLED".equals(appointment.getStatus()) || "COMPLETED".equals(appointment.getStatus())) throw new IllegalArgumentException("Appointment cannot be completed in its current status");

        MedicalRecord record=new MedicalRecord();
        record.setHospitalId(hospitalId); record.setPatientId(appointment.getPatientId()); record.setDoctorId(appointment.getDoctorId());
        record.setDiagnosis(request.diagnosis()); record.setSymptoms(request.symptoms()); record.setVitals(request.vitals());
        record.setClinicalNotes(request.clinicalNotes()); record.setVisitDate(LocalDate.now()); record=records.save(record);

        Prescription prescription=null;
        if (request.medicinesJson()!=null && !request.medicinesJson().isBlank()) {
            prescription=new Prescription(); prescription.setHospitalId(hospitalId); prescription.setPatientId(appointment.getPatientId());
            prescription.setDoctorId(appointment.getDoctorId()); prescription.setAppointmentId(appointment.getId());
            prescription.setDiagnosis(request.diagnosis()); prescription.setMedicinesJson(request.medicinesJson());
            prescription.setInstructions(request.instructions()); prescription.setFollowUpDate(request.followUpDate()); prescription=prescriptions.save(prescription);
            try {
                List<java.util.Map<String,Object>> prescribed = mapper.readValue(request.medicinesJson(), new TypeReference<List<java.util.Map<String,Object>>>(){});
                for (java.util.Map<String,Object> raw : prescribed) {
                    Integer medicineId = raw.get("medicineId") instanceof Number n ? n.intValue() : null;
                    String medicineName = raw.get("name") == null ? null : raw.get("name").toString();
                    Medicine medicine = medicineId != null ? medicines.findById(medicineId).orElseThrow(() -> new IllegalArgumentException("Medicine not found: "+medicineId)) : medicines.findFirstByHospitalIdAndNameIgnoreCase(hospitalId, medicineName).orElseThrow(() -> new IllegalArgumentException("Medicine not found in hospital: "+medicineName));
                    if (!hospitalId.equals(medicine.getHospitalId())) throw new IllegalArgumentException("Medicine does not belong to this hospital");
                    Object q=raw.get("quantity"); int quantity=q instanceof Number n?n.intValue():0;
                    if(quantity<=0) throw new IllegalArgumentException("Prescription quantity must be positive for "+medicine.getName());
                    PrescriptionMedicine pi=new PrescriptionMedicine(); pi.setPrescriptionId(prescription.getId()); pi.setMedicineId(medicine.getId()); pi.setQuantity(quantity); pi.setDispensedQuantity(0);
                    pi.setDosage(raw.get("dose") == null ? null : raw.get("dose").toString()); pi.setFrequency(raw.get("frequency") == null ? null : raw.get("frequency").toString());
                    Object days=raw.get("days"); pi.setDurationDays(days instanceof Number n?n.intValue():null); prescriptionItems.save(pi);
                }
            } catch (java.io.IOException e) { throw new IllegalArgumentException("Medicines must be a JSON array of structured medicine items"); }
        }

        LabOrder labOrder=null;
        if (request.labTestName()!=null && !request.labTestName().isBlank()) {
            labOrder=new LabOrder(); labOrder.setHospitalId(hospitalId); labOrder.setPatientId(appointment.getPatientId());
            labOrder.setDoctorId(appointment.getDoctorId()); labOrder.setAppointmentId(appointment.getId());
            labOrder.setTestPrice(java.math.BigDecimal.ZERO); labOrder.setTestName(request.labTestName());
            labOrder.setPriority(request.labPriority()==null ? "NORMAL" : request.labPriority()); labOrder.setClinicalNote(request.labClinicalNote());
            labOrder=labOrders.save(labOrder);
        }

        appointment.setStatus("COMPLETED"); appointment.setNotes(request.clinicalNotes()); appointments.save(appointment);
        billing.addConsultationCharge(hospitalId, appointment.getPatientId(), appointment.getId(), doctor.getConsultationFee());
        return new ConsultationResult(appointment,record,prescription,labOrder);
    }

    public record ConsultationRequest(String diagnosis,String symptoms,String vitals,String clinicalNotes,String medicinesJson,String instructions,LocalDate followUpDate,String labTestName,String labPriority,String labClinicalNote) {}
    public record ConsultationResult(Appointment appointment,MedicalRecord medicalRecord,Prescription prescription,LabOrder labOrder) {}
}
