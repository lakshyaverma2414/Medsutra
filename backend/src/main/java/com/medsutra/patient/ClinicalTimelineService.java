package com.medsutra.patient;

import com.medsutra.appointment.Appointment;
import com.medsutra.appointment.AppointmentRepository;
import com.medsutra.billing.Bill;
import com.medsutra.billing.BillRepository;
import com.medsutra.lab.LabOrder;
import com.medsutra.lab.LabOrderRepository;
import com.medsutra.lab.LabReport;
import com.medsutra.lab.LabReportRepository;
import com.medsutra.medical.MedicalRecord;
import com.medsutra.medical.MedicalRecordRepository;
import com.medsutra.medical.Prescription;
import com.medsutra.medical.PrescriptionRepository;
import com.medsutra.nursing.CareTask;
import com.medsutra.nursing.CareTaskRepository;
import com.medsutra.nursing.MedicationAdministration;
import com.medsutra.nursing.MedicationAdministrationRepository;
import com.medsutra.nursing.NursingObservation;
import com.medsutra.nursing.NursingObservationRepository;
import com.medsutra.ward.Admission;
import com.medsutra.ward.AdmissionRepository;
import com.medsutra.ward.DischargeDocument;
import com.medsutra.ward.DischargeDocumentRepository;
import com.medsutra.ward.InpatientNote;
import com.medsutra.ward.InpatientNoteRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

@Service
public class ClinicalTimelineService {
    private final AppointmentRepository appointments;
    private final MedicalRecordRepository records;
    private final PrescriptionRepository prescriptions;
    private final LabOrderRepository labOrders;
    private final LabReportRepository labReports;
    private final AdmissionRepository admissions;
    private final InpatientNoteRepository inpatientNotes;
    private final NursingObservationRepository observations;
    private final MedicationAdministrationRepository medicationAdministrations;
    private final CareTaskRepository careTasks;
    private final DischargeDocumentRepository dischargeDocuments;
    private final BillRepository bills;

    public ClinicalTimelineService(AppointmentRepository appointments, MedicalRecordRepository records,
                                   PrescriptionRepository prescriptions, LabOrderRepository labOrders,
                                   LabReportRepository labReports, AdmissionRepository admissions,
                                   InpatientNoteRepository inpatientNotes, NursingObservationRepository observations,
                                   MedicationAdministrationRepository medicationAdministrations,
                                   CareTaskRepository careTasks, DischargeDocumentRepository dischargeDocuments,
                                   BillRepository bills) {
        this.appointments = appointments;
        this.records = records;
        this.prescriptions = prescriptions;
        this.labOrders = labOrders;
        this.labReports = labReports;
        this.admissions = admissions;
        this.inpatientNotes = inpatientNotes;
        this.observations = observations;
        this.medicationAdministrations = medicationAdministrations;
        this.careTasks = careTasks;
        this.dischargeDocuments = dischargeDocuments;
        this.bills = bills;
    }

    public List<TimelineEvent> build(Integer hospitalId, Integer patientId) {
        List<TimelineEvent> events = new ArrayList<>();

        for (Appointment a : appointments.findByHospitalIdAndPatientIdOrderByAppointmentDateDesc(hospitalId, patientId)) {
            LocalDateTime at = at(a.getAppointmentDate(), a.getAppointmentTime(), a.getCreatedAt());
            events.add(event("APPOINTMENT", at, "Appointment", "Appointment #" + a.getId() + " · " + safe(a.getStatus()),
                    a.getId(), a.getStatus(), a.getDoctorId(), null));
        }
        for (MedicalRecord r : records.findByHospitalIdAndPatientIdOrderByVisitDateDesc(hospitalId, patientId)) {
            events.add(event("MEDICAL_RECORD", at(r.getVisitDate(), null, r.getCreatedAt()), "Clinical consultation",
                    join(r.getDiagnosis(), r.getSymptoms(), r.getClinicalNotes()), r.getId(), "RECORDED", r.getDoctorId(), null));
        }
        for (Prescription p : prescriptions.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId, patientId)) {
            events.add(event("PRESCRIPTION", p.getCreatedAt(), "Prescription",
                    join(p.getDiagnosis(), p.getInstructions()), p.getId(), "ISSUED", p.getDoctorId(), null));
        }
        for (LabOrder o : labOrders.findByHospitalIdAndPatientIdOrderByOrderedAtDesc(hospitalId, patientId)) {
            events.add(event("LAB_ORDER", o.getOrderedAt(), "Laboratory order",
                    join(o.getTestName(), o.getPriority()), o.getId(), o.getStatus(), o.getDoctorId(), null));
        }
        for (LabReport r : labReports.findByHospitalIdAndPatientIdOrderByReportedAtDesc(hospitalId, patientId)) {
            events.add(event("LAB_REPORT", r.getReportedAt(), "Laboratory report",
                    join(r.getResultSummary(), r.getReportText()), r.getId(), r.getStatus(), null, null));
        }

        for (Admission a : admissions.findByHospitalIdAndPatientIdOrderByAdmittedAtDesc(hospitalId, patientId)) {
            events.add(event("ADMISSION", a.getAdmittedAt(), "Hospital admission",
                    join(a.getAdmissionType(), a.getStatus()), a.getId(), a.getStatus(), null, a.getId()));
            if (a.getDischargedAt() != null) {
                events.add(event("DISCHARGE", a.getDischargedAt(), "Hospital discharge",
                        "Admission #" + a.getId() + " closed", a.getId(), "DISCHARGED", null, a.getId()));
            }

            for (InpatientNote n : inpatientNotes.findByHospitalIdAndAdmissionIdOrderByCreatedAtDesc(hospitalId, a.getId())) {
                events.add(event("INPATIENT_NOTE", n.getCreatedAt(), "Inpatient note",
                        join(n.getNoteType(), n.getNote()), n.getId(), n.getNoteType(), n.getDoctorId(), a.getId()));
            }
            for (NursingObservation o : observations.findByHospitalIdAndAdmissionIdOrderByRecordedAtDesc(hospitalId, a.getId())) {
                events.add(event("NURSING_OBSERVATION", o.getRecordedAt(), "Nursing observation",
                        join("Vitals recorded", o.getNotes()), o.getId(), "RECORDED", null, a.getId()));
            }
            for (MedicationAdministration m : medicationAdministrations.findByHospitalIdAndAdmissionIdOrderByAdministeredAtDesc(hospitalId, a.getId())) {
                events.add(event("MEDICATION_ADMINISTRATION", m.getAdministeredAt(), "Medication administration",
                        join(m.getMedicineName(), m.getDose(), m.getRoute()), m.getId(), m.getStatus(), null, a.getId()));
            }
            for (CareTask t : careTasks.findByHospitalIdAndAdmissionIdOrderByDueAtAsc(hospitalId, a.getId())) {
                LocalDateTime at = t.getCompletedAt() != null ? t.getCompletedAt() : (t.getDueAt() != null ? t.getDueAt() : t.getCreatedAt());
                events.add(event("CARE_TASK", at, "Care task", join(t.getTaskType(), t.getDescription()), t.getId(), t.getStatus(), null, a.getId()));
            }
        }

        for (DischargeDocument d : dischargeDocuments.findByHospitalIdAndPatientIdOrderByGeneratedAtDesc(hospitalId, patientId)) {
            events.add(event("DISCHARGE_DOCUMENT", d.getGeneratedAt(), "Discharge document",
                    join(d.getDocumentNumber(), d.getDiagnosis(), d.getConditionAtDischarge()), d.getId(), d.getStatus(), d.getDoctorId(), d.getAdmissionId()));
        }
        for (Bill b : bills.findByHospitalIdAndPatientIdOrderByCreatedAtDesc(hospitalId, patientId)) {
            events.add(event("BILL", b.getCreatedAt(), "Billing event",
                    join(b.getInvoiceNumber(), "Total ₹" + String.valueOf(b.getTotal()), "Status " + safe(b.getPaymentStatus())), b.getId(), b.getPaymentStatus(), null, b.getAdmissionId()));
        }

        events.sort(Comparator.comparing(TimelineEvent::timestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        return events;
    }

    private TimelineEvent event(String type, LocalDateTime timestamp, String title, String summary,
                                Integer sourceId, String status, Integer doctorId, Integer admissionId) {
        return new TimelineEvent(type, timestamp, title, truncate(summary), sourceId, status, doctorId, admissionId);
    }

    private LocalDateTime at(LocalDate date, LocalTime time, LocalDateTime fallback) {
        if (date == null) return fallback;
        return date.atTime(time == null ? LocalTime.MIDNIGHT : time);
    }

    private String join(String... values) {
        return Arrays.stream(values).filter(Objects::nonNull).map(String::trim).filter(v -> !v.isBlank()).reduce((a,b)->a+" · "+b).orElse("");
    }

    private String safe(String value) { return value == null ? "" : value; }

    private String truncate(String value) {
        if (value == null) return "";
        String normalized = value.replaceAll("\\s+", " ").trim();
        return normalized.length() <= 300 ? normalized : normalized.substring(0, 297) + "...";
    }

    public record TimelineEvent(String type, LocalDateTime timestamp, String title, String summary,
                                Integer sourceId, String status, Integer doctorId, Integer admissionId) {}
}
