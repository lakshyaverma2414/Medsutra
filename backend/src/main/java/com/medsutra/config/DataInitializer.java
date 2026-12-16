package com.medsutra.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.medsutra.doctor.Doctor;
import com.medsutra.doctor.DoctorRepository;

import com.medsutra.patient.Patient;
import com.medsutra.patient.PatientRepository;
import com.medsutra.patient.PatientAccount;
import com.medsutra.patient.PatientAccountRepository;

import com.medsutra.appointment.AppointmentService;
import com.medsutra.appointment.DoctorSchedule;
import com.medsutra.appointment.DoctorScheduleRepository;

import com.medsutra.ward.Ward;
import com.medsutra.ward.WardRepository;
import com.medsutra.ward.Bed;
import com.medsutra.ward.BedRepository;

import com.medsutra.hospital.Hospital;
import com.medsutra.hospital.HospitalRepository;

import com.medsutra.resource.BloodStock;
import com.medsutra.bloodbank.BloodBankService;
import com.medsutra.bloodbank.BloodInventoryBatch;
import com.medsutra.bloodbank.BloodInventoryBatchRepository;
import com.medsutra.resource.BloodStockRepository;
import com.medsutra.resource.Resource;
import com.medsutra.resource.ResourceRepository;

import com.medsutra.lab.LabTest;
import com.medsutra.lab.LabTestRepository;
import com.medsutra.pharmacy.Medicine;
import com.medsutra.pharmacy.MedicineRepository;

import com.medsutra.staff.Staff;
import com.medsutra.staff.StaffRepository;

import com.medsutra.ambulance.Ambulance;
import com.medsutra.ambulance.AmbulanceRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seed(
            HospitalRepository hospitals,
            DoctorRepository doctors,
            ResourceRepository resources,
            BloodStockRepository blood,
            BloodInventoryBatchRepository bloodBatches,
            PatientRepository patients,
            PatientAccountRepository patientAccounts,
            DoctorScheduleRepository schedules,
            WardRepository wards,
            BedRepository beds,
            LabTestRepository labTests,
            MedicineRepository medicines,
            StaffRepository staff,
            AmbulanceRepository ambulances,
            BloodBankService bloodBankService,
            AppointmentService appointmentService,
            PasswordEncoder encoder,
            ObjectMapper mapper,
            @Value("${SEED_DEMO_DATA:true}") boolean enabled) {

        return args -> {

            if (!enabled) {
                return;
            }

            /*
             * ---------------------------------------------------------
             * 1. HOSPITALS
             * ---------------------------------------------------------
             *
             * Only create hospitals when the database has none.
             * Existing hospitals are never duplicated.
             */
            if (hospitals.count() == 0) {

                List<Map<String, Object>> hospitalData =
                        mapper.readValue(
                                resource("/seed/hospitals.json"),
                                new TypeReference<>() {}
                        );

                for (Map<String, Object> x : hospitalData) {

                    Hospital h = new Hospital();

                    h.setName((String) x.get("name"));
                    h.setPhone((String) x.get("phone"));
                    h.setEmail((String) x.get("email"));
                    h.setPassword(encoder.encode("pass123"));
                    h.setAddress((String) x.get("address"));
                    h.setLat(((Number) x.get("lat")).doubleValue());
                    h.setLng(((Number) x.get("lng")).doubleValue());

                    h = hospitals.save(h);

                    for (int n = 1; n <= 2; n++) {

                        Ambulance am = new Ambulance();

                        am.setHospitalId(h.getId());
                        am.setRegistrationNumber(
                                "MED-AMB-" + h.getId() + "-" + n
                        );
                        am.setType(n == 1 ? "BLS" : "ALS");
                        am.setDriverName("Demo Driver " + n);
                        am.setDriverPhone(
                                "90000"
                                        + h.getId()
                                        + String.format("%02d", n)
                        );
                        am.setStatus("AVAILABLE");

                        ambulances.save(am);
                    }

                    for (String n : List.of(
                            "ICU_BED",
                            "VENTILATOR",
                            "GENERAL_BED",
                            "OXYGEN_CYLINDER",
                            "AMBULANCE")) {

                        Resource r = new Resource();

                        r.setHospitalId(h.getId());
                        r.setName(n);
                        r.setUnits(10);

                        resources.save(r);
                    }

                    for (String g : List.of(
                            "A_POSITIVE",
                            "A_NEGATIVE",
                            "B_POSITIVE",
                            "B_NEGATIVE",
                            "AB_POSITIVE",
                            "AB_NEGATIVE",
                            "O_POSITIVE",
                            "O_NEGATIVE")) {

                        BloodStock b = new BloodStock();

                        b.setHospitalId(h.getId());
                        b.setBloodGroup(g);
                        b.setUnits(20);

                        blood.save(b);

                        BloodInventoryBatch batch =
                                new BloodInventoryBatch();

                        batch.setHospitalId(h.getId());
                        batch.setBloodGroup(g);
                        batch.setUnits(20);
                        batch.setCollectionDate(
                                java.time.LocalDate.now().minusDays(5)
                        );
                        batch.setExpiryDate(
                                java.time.LocalDate.now().plusDays(37)
                        );
                        batch.setSource("DEMO_DONATION");

                        batchBatchesSave(bloodBatches, batch);
                    }
                }
            }

            /*
             * ---------------------------------------------------------
             * 2. STAFF
             * ---------------------------------------------------------
             *
             * Create demo staff only if the staff table is empty.
             */
            if (staff.count() == 0 && hospitals.count() > 0) {

                Hospital staffHospital = hospitals.findAll().get(0);

                String[][] demoStaff = {
                        {
                                "Dr. Staff Doctor",
                                "doctor.staff@medsutra.local",
                                "DOCTOR",
                                "Medicine"
                        },
                        {
                                "Demo Nurse",
                                "nurse@medsutra.local",
                                "NURSE",
                                "Nursing"
                        },
                        {
                                "Front Desk",
                                "reception@medsutra.local",
                                "RECEPTIONIST",
                                "Front Office"
                        },
                        {
                                "Lab Technician",
                                "lab@medsutra.local",
                                "LAB_TECHNICIAN",
                                "Laboratory"
                        },
                        {
                                "Pharmacist",
                                "pharmacy@medsutra.local",
                                "PHARMACIST",
                                "Pharmacy"
                        },
                        {
                                "Billing Staff",
                                "billing@medsutra.local",
                                "BILLING_STAFF",
                                "Billing"
                        },
                        {
                                "Emergency Coordinator",
                                "emergency@medsutra.local",
                                "EMERGENCY_COORDINATOR",
                                "Emergency"
                        },
                        {
                                "Blood Bank Staff",
                                "bloodbank@medsutra.local",
                                "BLOOD_BANK_STAFF",
                                "Blood Bank"
                        }
                };

                for (String[] x : demoStaff) {

                    Staff st = new Staff();

                    st.setHospitalId(staffHospital.getId());
                    st.setName(x[0]);
                    st.setEmail(x[1]);
                    st.setRole(x[2]);
                    st.setDepartment(x[3]);
                    st.setPassword(encoder.encode("pass123"));
                    st.setActive(true);

                    staff.save(st);
                }
            }

            /*
             * ---------------------------------------------------------
             * 3. DOCTORS + SCHEDULES
             * ---------------------------------------------------------
             *
             * This is the important fix.
             *
             * Existing hospitals do NOT prevent doctor seeding.
             *
             * Doctors are created only when the doctor table is empty.
             */
            if (doctors.count() == 0 && hospitals.count() > 0) {

                List<Map<String, Object>> doctorData =
                        mapper.readValue(
                                resource("/seed/doctors.json"),
                                new TypeReference<>() {}
                        );

                List<Hospital> saved = hospitals.findAll();

                for (int i = 0; i < doctorData.size(); i++) {

                    Map<String, Object> x = doctorData.get(i);

                    Hospital h = saved.get(i % saved.size());

                    Doctor d = new Doctor();

                    d.setName((String) x.get("name"));

                    @SuppressWarnings("unchecked")
                    List<String> specializations =
                            (List<String>) x.get("specialization");

                    d.setSpecialization(
                            specializations.toArray(String[]::new)
                    );

                    d.setHospitalId(h.getId());

                    d.setDepartment(
                            specializations.isEmpty()
                                    ? "General Medicine"
                                    : specializations.get(0)
                    );

                    d.setConsultationFee(
                            BigDecimal.valueOf(500)
                    );

                    d.setEmail(
                            i == 0
                                    ? "doctor.staff@medsutra.local"
                                    : "doctor" + i + "@medsutra.local"
                    );

                    d.setPhone(
                            "900000"
                                    + String.format("%04d", i)
                    );

                    d = doctors.save(d);

                    for (DayOfWeek day : new DayOfWeek[]{
                            DayOfWeek.MONDAY,
                            DayOfWeek.TUESDAY,
                            DayOfWeek.WEDNESDAY,
                            DayOfWeek.THURSDAY,
                            DayOfWeek.FRIDAY
                    }) {

                        DoctorSchedule ds =
                                new DoctorSchedule();

                        ds.setHospitalId(h.getId());
                        ds.setDoctorId(d.getId());
                        ds.setDayOfWeek(day);
                        ds.setStartTime(LocalTime.of(9, 0));
                        ds.setEndTime(LocalTime.of(13, 0));
                        ds.setSlotMinutes(30);
                        ds.setActive(true);

                        schedules.save(ds);
                    }
                }
            }

            /*
             * ---------------------------------------------------------
             * 4. LAB TESTS, WARDS, BEDS AND PATIENTS
             * ---------------------------------------------------------
             *
             * Only seed these when their corresponding tables are empty.
             */
            if (hospitals.count() > 0) {

                for (Hospital h : hospitals.findAll()) {

                    if (labTests.count() == 0) {

                        for (String[] t : new String[][]{
                                {
                                        "CBC",
                                        "Complete Blood Count",
                                        "BLOOD",
                                        "4.0-11.0 x10^9/L",
                                        "x10^9/L",
                                        "350"
                                },
                                {
                                        "LFT",
                                        "Liver Function Test",
                                        "BLOOD",
                                        "See report",
                                        "varies",
                                        "800"
                                },
                                {
                                        "RFT",
                                        "Renal Function Test",
                                        "BLOOD",
                                        "See report",
                                        "varies",
                                        "700"
                                },
                                {
                                        "URINE",
                                        "Urinalysis",
                                        "URINE",
                                        "See report",
                                        "varies",
                                        "250"
                                },
                                {
                                        "XRAY_CHEST",
                                        "Chest X-Ray",
                                        "OTHER",
                                        "Radiology interpretation",
                                        "—",
                                        "600"
                                }
                        }) {

                            LabTest lt = new LabTest();

                            lt.setHospitalId(h.getId());
                            lt.setTestCode(t[0]);
                            lt.setTestName(t[1]);
                            lt.setSpecimenType(t[2]);
                            lt.setReferenceRange(t[3]);
                            lt.setUnit(t[4]);
                            lt.setPrice(new BigDecimal(t[5]));
                            lt.setActive(true);

                            labTests.save(lt);
                        }
                    }

                    if (wards.count() == 0) {

                        for (String[] spec : new String[][]{
                                {
                                        "General Ward",
                                        "GENERAL",
                                        "20"
                                },
                                {
                                        "ICU",
                                        "ICU",
                                        "10"
                                },
                                {
                                        "Emergency",
                                        "EMERGENCY",
                                        "10"
                                }
                        }) {

                            Ward w = new Ward();

                            w.setHospitalId(h.getId());
                            w.setName(spec[0]);
                            w.setType(spec[1]);
                            w.setCapacity(
                                    Integer.parseInt(spec[2])
                            );

                            wards.save(w);

                            for (
                                    int n = 1;
                                    n <= Math.min(w.getCapacity(), 5);
                                    n++
                            ) {

                                Bed bed = new Bed();

                                bed.setHospitalId(h.getId());
                                bed.setWardId(w.getId());

                                bed.setBedNumber(
                                        spec[1].substring(
                                                0,
                                                Math.min(
                                                        3,
                                                        spec[1].length()
                                                )
                                        ) + "-" + n
                                );

                                bed.setStatus("AVAILABLE");

                                beds.save(bed);
                            }
                        }
                    }

                    if (patients.count() == 0) {

                        for (int n = 1; n <= 3; n++) {

                            Patient p = new Patient();

                            p.setHospitalId(h.getId());
                            p.setName(
                                    "Demo Patient " + n
                            );
                            p.setAge(25 + n);
                            p.setGender(
                                    n % 2 == 0
                                            ? "FEMALE"
                                            : "MALE"
                            );
                            p.setBloodGroup(
                                    n == 1
                                            ? "O_POSITIVE"
                                            : n == 2
                                                    ? "A_POSITIVE"
                                                    : "B_POSITIVE"
                            );
                            p.setPhone(
                                    "91111000"
                                            + h.getId()
                                            + n
                            );
                            p.setEmail(
                                    "patient"
                                            + h.getId()
                                            + n
                                            + "@medsutra.local"
                            );
                            p.setCondition(
                                    "Routine consultation"
                            );

                            p = patients.save(p);

                            PatientAccount pa =
                                    new PatientAccount();

                            pa.setPatientId(p.getId());
                            pa.setHospitalId(h.getId());
                            pa.setEmail(p.getEmail());
                            pa.setPassword(
                                    encoder.encode("pass123")
                            );
                            pa.setActive(true);

                            patientAccounts.save(pa);
                        }
                    }
                }
            }

            bloodBankService.reconcileAllHospitals(
                    hospitals.findAll().stream().map(Hospital::getId).toList()
            );
            doctors.findAll().forEach(d ->
                    appointmentService.ensureDefaultScheduleForDoctor(d.getHospitalId(), d.getId())
            );
            for (Hospital h : hospitals.findAll()) {
                if (medicines.findByHospitalId(h.getId()).isEmpty()) {
                    String[][] starterMeds = {
                            {"Paracetamol", "500mg", "TABLET", "120", "25", "12.00"},
                            {"Amoxicillin", "500mg", "CAPSULE", "80", "20", "35.00"},
                            {"Atorvastatin", "20mg", "TABLET", "90", "15", "28.00"},
                            {"Azithromycin", "500mg", "TABLET", "60", "15", "45.00"},
                            {"Metformin", "500mg", "TABLET", "100", "20", "18.00"},
                            {"Pantoprazole", "40mg", "CAPSULE", "110", "20", "22.00"}
                    };
                    for (String[] row : starterMeds) {
                        Medicine med = new Medicine();
                        med.setHospitalId(h.getId());
                        med.setName(row[0]);
                        med.setStrength(row[1]);
                        med.setUnit(row[2]);
                        med.setStock(Integer.valueOf(row[3]));
                        med.setReorderLevel(Integer.valueOf(row[4]));
                        med.setUnitPrice(new BigDecimal(row[5]));
                        med.setExpiryDate(java.time.LocalDate.now().plusMonths(18));
                        med.setSupplier("MedSutra Central Pharma");
                        medicines.save(med);
                    }
                }
            }
        };
    }

    private void batchBatchesSave(
            BloodInventoryBatchRepository repo,
            BloodInventoryBatch batch) {

        repo.save(batch);
    }

    private InputStream resource(String path) {
        return getClass().getResourceAsStream(path);
    }
}