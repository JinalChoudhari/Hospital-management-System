package com.medicare.config;

import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.repository.*;
import com.medicare.service.NotificationService;
import com.medicare.service.SettingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/**
 * Inserts FICTIONAL demo data the first time the application starts on an empty database.
 * Turn it off with medicare.seed-demo-data=false in application.properties.
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final StaffRepository staff;
    private final AppointmentRepository appointments;
    private final ConsultationRepository consultations;
    private final PrescriptionRepository prescriptions;
    private final RoomRepository rooms;
    private final BedRepository beds;
    private final AdmissionRepository admissions;
    private final MedicineRepository medicines;
    private final MedicineBatchRepository batches;
    private final StockMovementRepository movements;
    private final LabTestRepository labTests;
    private final LabRequestRepository labRequests;
    private final LabResultRepository labResults;
    private final InvoiceRepository invoices;
    private final PaymentRepository payments;
    private final PasswordEncoder encoder;
    private final SettingService settings;
    private final NotificationService notifications;

    @Value("${medicare.seed-demo-data:true}")
    private boolean seed;

    public DataSeeder(UserRepository users, DepartmentRepository departments, DoctorRepository doctors, PatientRepository patients,
                      StaffRepository staff, AppointmentRepository appointments, ConsultationRepository consultations,
                      PrescriptionRepository prescriptions, RoomRepository rooms, BedRepository beds, AdmissionRepository admissions,
                      MedicineRepository medicines, MedicineBatchRepository batches, StockMovementRepository movements,
                      LabTestRepository labTests, LabRequestRepository labRequests, LabResultRepository labResults,
                      InvoiceRepository invoices, PaymentRepository payments, PasswordEncoder encoder,
                      SettingService settings, NotificationService notifications) {
        this.users = users; this.departments = departments; this.doctors = doctors; this.patients = patients;
        this.staff = staff; this.appointments = appointments; this.consultations = consultations;
        this.prescriptions = prescriptions; this.rooms = rooms; this.beds = beds; this.admissions = admissions;
        this.medicines = medicines; this.batches = batches; this.movements = movements; this.labTests = labTests;
        this.labRequests = labRequests; this.labResults = labResults; this.invoices = invoices; this.payments = payments;
        this.encoder = encoder; this.settings = settings; this.notifications = notifications;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seed || users.count() > 0) return;

        settings.set(SettingService.HOSPITAL_NAME, "MediCare Hospital");
        settings.set(SettingService.HOSPITAL_ADDRESS, "12 Wellness Avenue, Pimpri-Chinchwad, Maharashtra");
        settings.set(SettingService.HOSPITAL_PHONE, "+91 20 5550 0100");
        settings.set(SettingService.TAX_PERCENT, "0");
        settings.set(SettingService.BOOKING_DAYS, "60");

        // ---------------- departments
        Map<String, Department> dept = new LinkedHashMap<>();
        String[][] deptData = {
                {"Cardiology", "Heart and vascular care", "Block A, Floor 2"},
                {"Neurology", "Brain, spine and nervous system", "Block A, Floor 3"},
                {"Orthopedics", "Bones, joints and sports injuries", "Block B, Floor 1"},
                {"Dermatology", "Skin, hair and nail care", "Block B, Floor 2"},
                {"Pediatrics", "Child health from birth to adolescence", "Block C, Floor 1"},
                {"General Medicine", "Primary care and internal medicine", "Block C, Floor 2"},
                {"Gynecology", "Women's health and maternity", "Block D, Floor 1"}};
        for (String[] d : deptData) {
            Department x = new Department();
            x.setName(d[0]); x.setDescription(d[1]); x.setLocation(d[2]); x.setPhone("+91 20 5550 01" + (10 + dept.size()));
            dept.put(d[0], departments.save(x));
        }

        // ---------------- admin + receptionist
        User admin = user("admin@medicare.com", "Administrator", "Admin@123", Role.ADMIN);
        staffProfile(admin, null, "Hospital Administrator", "+91 98900 11111");
        User admin2 = user("admin2@medicare.com", "Priya Deshpande", "Admin@123", Role.ADMIN);
        staffProfile(admin2, dept.get("General Medicine"), "Pharmacy & Lab In-charge", "+91 98900 22222");
        User reception = user("reception@medicare.com", "Rhea Kulkarni", "Reception@123", Role.RECEPTIONIST);
        staffProfile(reception, null, "Front Desk Executive", "+91 98900 33333");
        User reception2 = user("reception2@medicare.com", "Sameer Patil", "Reception@123", Role.RECEPTIONIST);
        staffProfile(reception2, null, "Billing Desk Executive", "+91 98900 44444");

        // ---------------- doctors
        Object[][] docData = {
                {"Dr. Anil Mehta", "Cardiology", "MD, DM (Cardiology)", "Interventional Cardiologist", "800", "MON,TUE,WED,THU,FRI,SAT"},
                {"Dr. Sunita Iyer", "Neurology", "MD, DM (Neurology)", "Neurologist", "900", "MON,WED,FRI"},
                {"Dr. Imran Khan", "General Medicine", "MBBS, MD (Medicine)", "General Physician", "500", "MON,TUE,WED,THU,FRI,SAT"},
                {"Dr. Meera Rao", "Pediatrics", "MBBS, DCH", "Pediatrician", "600", "MON,TUE,WED,THU,FRI"},
                {"Dr. Kabir Shah", "Orthopedics", "MS (Ortho)", "Orthopedic Surgeon", "700", "TUE,THU,SAT"},
                {"Dr. Nisha Nair", "Dermatology", "MD (Dermatology)", "Dermatologist", "600", "MON,TUE,THU,FRI"},
                {"Dr. Farah Das", "Gynecology", "MS (OBG)", "Gynecologist", "700", "MON,TUE,WED,THU,FRI"}};
        List<Doctor> docs = new ArrayList<>();
        int n = 1;
        for (Object[] d : docData) {
            User u = user("doctor" + n + "@medicare.com", (String) d[0], "Doctor@123", Role.DOCTOR);
            Doctor doc = new Doctor();
            doc.setUser(u);
            doc.setDepartment(dept.get((String) d[1]));
            doc.setQualification((String) d[2]);
            doc.setSpecialization((String) d[3]);
            doc.setConsultationFee(new BigDecimal((String) d[4]));
            doc.setAvailableDays((String) d[5]);
            doc.setPhone("+91 98900 5" + (1000 + n));
            doctors.save(doc);
            doc.setDoctorCode(String.format("DOC%04d", doc.getId()));
            docs.add(doc);
            n++;
        }

        // ---------------- patients
        Object[][] patData = {
                {"Aarav Sharma", LocalDate.of(1988, 4, 12), Gender.MALE, "9890011001", "A+", true},
                {"Ananya Verma", LocalDate.of(1995, 9, 3), Gender.FEMALE, "9890011002", "O+", true},
                {"Rohan Joshi", LocalDate.of(1979, 1, 25), Gender.MALE, "9890011003", "B+", false},
                {"Sneha Kulkarni", LocalDate.of(2001, 6, 18), Gender.FEMALE, "9890011004", "AB+", false},
                {"Vikram Singh", LocalDate.of(1965, 11, 30), Gender.MALE, "9890011005", "O-", false},
                {"Kavya Reddy", LocalDate.of(2016, 2, 8), Gender.FEMALE, "9890011006", "A-", false},
                {"Manish Gupta", LocalDate.of(1990, 7, 21), Gender.MALE, "9890011007", "B-", false},
                {"Pooja Menon", LocalDate.of(1983, 3, 14), Gender.FEMALE, "9890011008", "O+", false}};
        List<Patient> pats = new ArrayList<>();
        n = 1;
        for (Object[] d : patData) {
            Patient p = new Patient();
            p.setFullName((String) d[0]);
            p.setDateOfBirth((LocalDate) d[1]);
            p.setGender((Gender) d[2]);
            p.setPhone((String) d[3]);
            p.setBloodGroup((String) d[4]);
            p.setAddress("Flat " + (100 + n) + ", Green Park Residency, Pimpri-Chinchwad");
            p.setEmergencyContactName("Family member of " + ((String) d[0]).split(" ")[0]);
            p.setEmergencyContactPhone("98900990" + (10 + n));
            p.setMedicalBackground(n == 1 ? "Mild hypertension, on regular medication." : null);
            p.setAllergies(n == 2 ? "Penicillin" : null);
            p.setRegisteredAt(LocalDateTime.now().minusDays(n % 7).minusHours(n));
            if ((Boolean) d[5]) {
                User u = user("patient" + n + "@medicare.com", (String) d[0], "Patient@123", Role.PATIENT);
                p.setUser(u);
                p.setEmail(u.getEmail());
            }
            patients.save(p);
            p.setPatientCode(String.format("PAT%06d", p.getId()));
            pats.add(p);
            n++;
        }

        // ---------------- rooms and beds
        addRoom("G-101", "General Ward", RoomType.GENERAL, "800", 4);
        addRoom("G-102", "General Ward", RoomType.GENERAL, "800", 4);
        addRoom("P-201", "Private Wing", RoomType.PRIVATE, "2500", 2);
        addRoom("P-202", "Private Wing", RoomType.PRIVATE, "2500", 2);
        addRoom("ICU-1", "Intensive Care", RoomType.ICU, "6000", 3);

        // ---------------- pharmacy
        Object[][] meds = {
                {"Paracetamol 500mg", "Analgesic", "tablet", "2", 100, 600, 400},
                {"Amoxicillin 500mg", "Antibiotic", "capsule", "8", 60, 300, 250},
                {"Cetirizine 10mg", "Antihistamine", "tablet", "3", 50, 200, 150},
                {"Metformin 500mg", "Antidiabetic", "tablet", "4", 80, 500, 300},
                {"Atorvastatin 10mg", "Cardiac", "tablet", "9", 60, 400, 350},
                {"Amlodipine 5mg", "Cardiac", "tablet", "5", 60, 400, 300},
                {"Omeprazole 20mg", "Antacid", "capsule", "6", 60, 300, 280},
                {"ORS Sachet", "Rehydration", "sachet", "15", 40, 150, 120},
                {"Ibuprofen 400mg", "Analgesic", "tablet", "3", 80, 400, 380},
                {"Azithromycin 500mg", "Antibiotic", "tablet", "25", 40, 120, 100},
                {"Salbutamol Inhaler", "Respiratory", "inhaler", "120", 10, 8, 8},
                {"Vitamin D3 60000 IU", "Supplement", "capsule", "30", 30, 90, 90}};
        n = 0;
        for (Object[] m : meds) {
            Medicine med = new Medicine();
            med.setName((String) m[0]); med.setCategory((String) m[1]); med.setUnit((String) m[2]);
            med.setUnitPrice(new BigDecimal((String) m[3])); med.setReorderLevel((Integer) m[4]);
            medicines.save(med);
            MedicineBatch b = new MedicineBatch();
            b.setMedicine(med);
            b.setBatchNumber("B" + (2601 + n));
            b.setReceivedDate(LocalDate.now().minusDays(40));
            b.setInitialQuantity((Integer) m[5]);
            b.setQuantity((Integer) m[6]);
            // Vitamin D3 batch is close to expiry to demonstrate alerts
            b.setExpiryDate(((String) m[0]).startsWith("Vitamin") ? LocalDate.now().plusDays(20) : LocalDate.now().plusMonths(12 + n % 6));
            batches.save(b);
            med.getBatches().add(b);
            StockMovement sm = new StockMovement();
            sm.setMedicine(med); sm.setBatch(b); sm.setType(StockMovementType.RECEIVED);
            sm.setQuantity((Integer) m[5]); sm.setReference("Opening stock"); sm.setCreatedBy("system");
            movements.save(sm);
            n++;
        }
        Medicine ors = medicines.findByNameIgnoreCase("ORS Sachet").orElseThrow();
        MedicineBatch expired = new MedicineBatch();
        expired.setMedicine(ors); expired.setBatchNumber("B2001-OLD"); expired.setReceivedDate(LocalDate.now().minusMonths(20));
        expired.setExpiryDate(LocalDate.now().minusDays(15)); expired.setInitialQuantity(30); expired.setQuantity(12);
        batches.save(expired);
        ors.getBatches().add(expired);

        // ---------------- laboratory catalogue
        Object[][] tests = {{"Complete Blood Count (CBC)", "Blood test", "350"}, {"Lipid Profile", "Blood test", "600"},
                {"Fasting Blood Sugar", "Blood test", "120"}, {"Urine Routine", "Urine test", "150"},
                {"Chest X-Ray", "X-ray", "500"}, {"ECG", "ECG", "400"}, {"MRI Brain", "MRI", "6000"}, {"CT Scan Abdomen", "CT scan", "4500"}};
        for (Object[] t : tests) {
            LabTest lt = new LabTest();
            lt.setName((String) t[0]); lt.setCategory((String) t[1]); lt.setPrice(new BigDecimal((String) t[2]));
            labTests.save(lt);
        }

        // ---------------- appointments (history, today and upcoming)
        LocalDate today = LocalDate.now();
        Doctor cardio = docs.get(0), neuro = docs.get(1), general = docs.get(2), peds = docs.get(3);
        Patient aarav = pats.get(0), ananya = pats.get(1), rohan = pats.get(2), sneha = pats.get(3), vikram = pats.get(4), kavya = pats.get(5);

        // a few completed visits over the last days (for charts)
        for (int i = 1; i <= 6; i++) {
            appt(pats.get(i % pats.size()), docs.get(i % 4), today.minusDays(i), LocalTime.of(9 + i % 5, 0), AppointmentStatus.COMPLETED, "Follow-up visit", false);
        }
        appt(rohan, general, today.minusDays(2), LocalTime.of(15, 30), AppointmentStatus.CANCELLED, "Fever", false);

        // 1) fully documented consultation with prescription, lab request and bill
        Appointment done = appt(aarav, cardio, today.minusDays(3), LocalTime.of(10, 0), AppointmentStatus.COMPLETED, "Chest discomfort and high BP readings", false);
        Consultation c = new Consultation();
        c.setAppointment(done); c.setPatient(aarav); c.setDoctor(cardio);
        c.setSymptoms("Occasional chest tightness on exertion, headaches in the morning.");
        c.setObservations("BP 150/94 mmHg, pulse 82/min, no pedal oedema.");
        c.setDiagnosis("Stage 1 hypertension with dyslipidaemia (suspected).");
        c.setTreatmentPlan("Start antihypertensive and statin, lifestyle changes, review in 2 weeks with lipid profile.");
        consultations.save(c);
        Prescription rx = new Prescription();
        rx.setConsultation(c); rx.setPatient(aarav); rx.setDoctor(cardio); rx.setNotes("Take after meals. Avoid excess salt.");
        rxItem(rx, "Amlodipine 5mg", "5 mg", "Once daily (morning)", "30 days", 30);
        rxItem(rx, "Atorvastatin 10mg", "10 mg", "Once daily (night)", "30 days", 30);
        prescriptions.save(rx);
        LabTest lipid = labTests.findAllByOrderByCategoryAscNameAsc().stream().filter(t -> t.getName().equals("Lipid Profile")).findFirst().orElseThrow();
        LabRequest lr = new LabRequest();
        lr.setPatient(aarav); lr.setConsultation(c); lr.setDoctor(cardio); lr.setTest(lipid); lr.setStatus(LabStatus.COMPLETED);
        lr.setRequestedAt(LocalDateTime.now().minusDays(3));
        labRequests.save(lr);
        LabResult res = new LabResult();
        res.setRequest(lr);
        res.setResultText("Total cholesterol 238 mg/dL\nLDL 158 mg/dL\nHDL 41 mg/dL\nTriglycerides 190 mg/dL\n(Values as measured; clinical interpretation by the doctor.)");
        res.setEnteredBy("Priya Deshpande (ADMIN)");
        labResults.save(res);
        lr.setResult(res);
        Invoice inv = new Invoice();
        inv.setPatient(aarav);
        invoices.save(inv);
        inv.setInvoiceNumber(String.format("INV%06d", inv.getId()));
        invItem(inv, "Consultation - " + cardio.getName(), ChargeType.CONSULTATION, 1, "800");
        invItem(inv, "Lab test: Lipid Profile", ChargeType.LABORATORY, 1, "600");
        inv.recalculate(BigDecimal.ZERO);
        Payment pay = new Payment();
        pay.setInvoice(inv); pay.setAmount(new BigDecimal("500")); pay.setMethod(PaymentMethod.UPI); pay.setReference("UPI-DEMO-1001"); pay.setRecordedBy("Rhea Kulkarni (RECEPTIONIST)");
        payments.save(pay);
        inv.getPayments().add(pay);
        inv.setPaidAmount(new BigDecimal("500"));
        inv.refreshStatus();

        // 2) today's schedule
        appt(ananya, cardio, today, LocalTime.of(15, 0), AppointmentStatus.CONFIRMED, "Palpitations", false);
        appt(rohan, cardio, today, LocalTime.of(16, 0), AppointmentStatus.PENDING, "Routine heart check-up", false);
        appt(sneha, general, today, LocalTime.of(12, 0), AppointmentStatus.CONFIRMED, "Persistent cough", true);
        appt(kavya, peds, today, LocalTime.of(11, 0), AppointmentStatus.CONFIRMED, "Vaccination review", false);
        // 3) upcoming
        appt(aarav, general, today.plusDays(2), LocalTime.of(11, 0), AppointmentStatus.CONFIRMED, "General check-up", false);
        appt(ananya, neuro, today.plusDays(3), LocalTime.of(10, 30), AppointmentStatus.PENDING, "Recurring migraine", false);
        appt(vikram, cardio, today.plusDays(1), LocalTime.of(9, 30), AppointmentStatus.CONFIRMED, "Post-discharge follow-up", false);

        // ---------------- admissions
        Bed b1 = beds.findAll().stream().filter(b -> b.getLabel().equals("G-101-B1")).findFirst().orElseThrow();
        Admission adm = new Admission();
        adm.setPatient(vikram); adm.setDoctor(cardio); adm.setBed(b1); adm.setReason("Observation after chest pain episode");
        adm.setAdmittedAt(LocalDateTime.now().minusDays(1)); adm.setNursingAssignment("Nurse Joseph (day), Nurse Lata (night)");
        adm.setTreatmentStatus("Stable, under observation");
        admissions.save(adm);
        adm.setAdmissionCode(String.format("ADM%06d", adm.getId()));
        b1.setStatus(BedStatus.OCCUPIED);
        Bed b2 = beds.findAll().stream().filter(b -> b.getLabel().equals("P-201-B2")).findFirst().orElseThrow();
        b2.setStatus(BedStatus.RESERVED);

        // ---------------- a few demo notifications
        notifications.notifyUser(aarav.getUser(), "Lab report coming soon", "Your Lipid Profile is being reviewed by Dr. Anil Mehta.", NotificationType.LAB, "/portal/lab");
        notifications.notifyUser(aarav.getUser(), "Prescription generated", "Dr. Anil Mehta prescribed 2 medicine(s).", NotificationType.PRESCRIPTION, "/prescriptions/" + rx.getId());
        notifications.notifyUser(aarav.getUser(), "Payment pending", "Invoice " + inv.getInvoiceNumber() + " has a balance of ₹900.", NotificationType.BILLING, "/billing/" + inv.getId());
        notifications.notifyDoctor(cardio, "Lab result ready for review", "Lipid Profile for Aarav Sharma is completed.", NotificationType.LAB, "/lab/" + lr.getId());
        notifications.notifyUser(reception, "Appointment request", "Rohan Joshi is waiting for confirmation today at 04:00 PM.", NotificationType.APPOINTMENT, "/appointments");
        notifications.notifyUser(admin, "Prescription ready to dispense", "Prescription for Aarav Sharma awaits dispensing.", NotificationType.PRESCRIPTION, "/pharmacy/dispense");
        notifications.checkInventoryAlerts();
        System.out.println(">>> MediCare demo data created. Sign in with admin@medicare.com / Admin@123");
    }

    // ---------------------------------------------------------------- helpers
    private User user(String email, String name, String password, Role role) {
        User u = new User();
        u.setEmail(email); u.setFullName(name); u.setPassword(encoder.encode(password)); u.setRole(role);
        return users.save(u);
    }

    private void staffProfile(User u, Department d, String designation, String phone) {
        Staff s = new Staff();
        s.setUser(u); s.setDepartment(d); s.setDesignation(designation); s.setPhone(phone);
        staff.save(s);
    }

    private Appointment appt(Patient p, Doctor d, LocalDate date, LocalTime time, AppointmentStatus status, String reason, boolean checkedIn) {
        Appointment a = new Appointment();
        a.setPatient(p); a.setDoctor(d); a.setDepartment(d.getDepartment());
        a.setAppointmentDate(date); a.setAppointmentTime(time); a.setStatus(status); a.setReason(reason);
        a.setCheckedIn(checkedIn); a.setCreatedBy("system (demo data)"); a.setReminderSent(date.isBefore(LocalDate.now()));
        appointments.save(a);
        a.setAppointmentCode(String.format("APT%06d", a.getId()));
        return a;
    }

    private void rxItem(Prescription rx, String medName, String dosage, String frequency, String duration, int qty) {
        PrescriptionItem i = new PrescriptionItem();
        i.setPrescription(rx);
        i.setMedicineName(medName);
        i.setMedicine(medicines.findByNameIgnoreCase(medName).orElse(null));
        i.setDosage(dosage); i.setFrequency(frequency); i.setDuration(duration); i.setQuantity(qty);
        i.setInstructions("After food");
        rx.getItems().add(i);
    }

    private void invItem(Invoice inv, String desc, ChargeType type, int qty, String price) {
        InvoiceItem it = new InvoiceItem();
        it.setInvoice(inv); it.setDescription(desc); it.setType(type); it.setQuantity(qty); it.setUnitPrice(new BigDecimal(price));
        it.calculate();
        inv.getItems().add(it);
    }

    private void addRoom(String number, String ward, RoomType type, String rate, int bedCount) {
        Room r = new Room();
        r.setRoomNumber(number); r.setWard(ward); r.setType(type); r.setDailyRate(new BigDecimal(rate));
        rooms.save(r);
        for (int i = 1; i <= bedCount; i++) {
            Bed b = new Bed();
            b.setRoom(r); b.setBedNumber("B" + i);
            beds.save(b);
            r.getBeds().add(b);
        }
    }
}
