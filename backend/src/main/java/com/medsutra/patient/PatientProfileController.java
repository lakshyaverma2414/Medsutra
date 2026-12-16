package com.medsutra.patient;
import org.springframework.security.access.prepost.PreAuthorize;

import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.billing.Bill;
import com.medsutra.billing.BillRepository;
import com.medsutra.common.AuthUtil;
import com.medsutra.lab.LabOrder;
import com.medsutra.lab.LabOrderRepository;
import com.medsutra.lab.LabReport;
import com.medsutra.lab.LabReportRepository;
import com.medsutra.medical.MedicalRecord;
import com.medsutra.medical.MedicalRecordRepository;
import com.medsutra.medical.Prescription;
import com.medsutra.medical.PrescriptionRepository;
import com.medsutra.ward.Admission;
import com.medsutra.ward.AdmissionRepository;
import com.medsutra.ward.InpatientNote;
import com.medsutra.ward.InpatientNoteRepository;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/patients")
@PreAuthorize("hasAnyRole('HOSPITAL_ADMIN','DOCTOR','NURSE','RECEPTIONIST','LAB_TECHNICIAN','PHARMACIST','BILLING_STAFF','EMERGENCY_COORDINATOR','PATIENT')")
public class PatientProfileController {
    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;
    private final PrescriptionRepository prescriptions;
    private final LabOrderRepository labOrders;
    private final LabReportRepository labReports;
    private final AdmissionRepository admissions;
    private final InpatientNoteRepository inpatientNotes;
    private final BillRepository bills;
    private final AuthUtil auth;

    public PatientProfileController(PatientRepository patients, AppointmentRepository appointments,
                                    MedicalRecordRepository records, PrescriptionRepository prescriptions,
                                    LabOrderRepository labOrders, LabReportRepository labReports,
                                    AdmissionRepository admissions, InpatientNoteRepository inpatientNotes,
                                    BillRepository bills, AuthUtil auth) {
        this.patients = patients; this.appointments = appointments; this.records = records;
        this.prescriptions = prescriptions; this.labOrders = labOrders; this.labReports = labReports;
        this.admissions = admissions; this.inpatientNotes = inpatientNotes; this.bills = bills; this.auth = auth;
    }

    @GetMapping("/{patientId}/profile")
    public PatientProfile profile(Authentication authentication, @PathVariable Integer patientId) {
        Integer hospitalId = auth.hospitalId(authentication);
        Patient patient = patients.findById(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        ensureOwnership(patient, hospitalId);
        if (auth.isPatient(authentication) && !patientId.equals(auth.patientId(authentication))) throw new IllegalArgumentException("Not authorized");
        return buildProfile(hospitalId, patient);
    }

    @PatchMapping("/{patientId}/profile")
    @Transactional
    public Patient updateProfile(Authentication authentication, @PathVariable Integer patientId,
                                 @RequestBody ProfileUpdate request) {
        Integer hospitalId = auth.hospitalId(authentication);
        Patient patient = patients.findById(patientId).orElseThrow(() -> new IllegalArgumentException("Patient not found"));
        ensureOwnership(patient, hospitalId);
        if (auth.isPatient(authentication) && !patientId.equals(auth.patientId(authentication))) throw new IllegalArgumentException("Not authorized");
        if (request.name() != null) patient.setName(request.name().trim());
        if (request.age() != null) patient.setAge(request.age());
        if (request.bloodGroup() != null) patient.setBloodGroup(request.bloodGroup());
        if (request.phone() != null) patient.setPhone(request.phone());
        if (request.email() != null) patient.setEmail(request.email());
        if (request.gender() != null) patient.setGender(request.gender());
        if (request.address() != null) patient.setAddress(request.address());
        if (request.allergies() != null) patient.setAllergies(request.allergies());
        if (request.emergencyContact() != null) patient.setEmergencyContact(request.emergencyContact());
        if (request.medicalHistory() != null) patient.setMedicalHistory(request.medicalHistory());
        if (request.condition() != null) patient.setCondition(request.condition());
        if (request.dateOfBirth() != null) patient.setDateOfBirth(request.dateOfBirth());
        return patients.save(patient);
    }

    private PatientProfile buildProfile(Integer hospitalId, Patient patient) {
        List<Appointment> appointmentList = appointments.findByHospitalIdAndPatientIdOrderByAppointmentDateDesc(hospitalId, patient.getId());
        List<MedicalRecord> recordList = records.findByHospitalIdAndPatientIdOrderByVisitDateDesc(hospitalId, patient.getId());
        List<Prescription> prescriptionList = prescriptions.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId, patient.getId());
        List<LabOrder> labOrderList = labOrders.findByHospitalIdAndPatientIdOrderByOrderedAtDesc(hospitalId, patient.getId());
        List<LabReport> labReportList = labReports.findByHospitalIdAndPatientIdOrderByReportedAtDesc(hospitalId, patient.getId());
        List<Admission> admissionList = admissions.findByHospitalIdAndPatientIdOrderByAdmittedAtDesc(hospitalId, patient.getId());
        List<InpatientNote> noteList = inpatientNotes.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId, patient.getId());
        List<Bill> billList = bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId, patient.getId());
        return new PatientProfile(patient, appointmentList, recordList, prescriptionList, labOrderList,
                labReportList, admissionList, noteList, billList);
    }

    private void ensureOwnership(Patient patient, Integer hospitalId) {
        if (!hospitalId.equals(patient.getHospitalId())) throw new IllegalArgumentException("Not authorized");
    }

    public record ProfileUpdate(String name, Integer age, String bloodGroup, String phone, String email,
                                String gender, String address, String allergies, String emergencyContact,
                                String medicalHistory, String condition, java.time.LocalDate dateOfBirth) {}

    public record PatientProfile(Patient patient, List<Appointment> appointments, List<MedicalRecord> medicalRecords,
                                 List<Prescription> prescriptions, List<LabOrder> labOrders, List<LabReport> labReports,
                                 List<Admission> admissions, List<InpatientNote> inpatientNotes, List<Bill> bills) {}
}
