package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;

/** Collects the figures shown on each role's dashboard. */
@Service
public class DashboardService {
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd MMM");
    private static final List<AppointmentStatus> OPEN = List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);

    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final AppointmentRepository appointments;
    private final BedRepository beds;
    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final MedicineRepository medicines;
    private final MedicineBatchRepository batches;
    private final LabRequestRepository labRequests;
    private final AuditLogRepository auditLogs;
    private final AdmissionRepository admissions;
    private final ConsultationRepository consultations;
    private final PrescriptionRepository prescriptions;
    private final StaffRepository staff;
    private final CurrentUserService currentUser;

    public DashboardService(PatientRepository patients, DoctorRepository doctors, AppointmentRepository appointments,
                            BedRepository beds, PaymentRepository payments, InvoiceRepository invoices,
                            MedicineRepository medicines, MedicineBatchRepository batches, LabRequestRepository labRequests,
                            AuditLogRepository auditLogs, AdmissionRepository admissions, ConsultationRepository consultations,
                            PrescriptionRepository prescriptions, StaffRepository staff, CurrentUserService currentUser) {
        this.patients = patients;
        this.doctors = doctors;
        this.appointments = appointments;
        this.beds = beds;
        this.payments = payments;
        this.invoices = invoices;
        this.medicines = medicines;
        this.batches = batches;
        this.labRequests = labRequests;
        this.auditLogs = auditLogs;
        this.admissions = admissions;
        this.consultations = consultations;
        this.prescriptions = prescriptions;
        this.staff = staff;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> admin(int days) {
        days = Math.max(1, Math.min(days, 60));
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalPatients", patients.count());
        m.put("todayAppointments", appointments.countByAppointmentDate(today));
        m.put("bedsAvailable", beds.countByStatus(BedStatus.AVAILABLE));
        m.put("bedsOccupied", beds.countByStatus(BedStatus.OCCUPIED));
        m.put("bedsReserved", beds.countByStatus(BedStatus.RESERVED));
        m.put("activeDoctors", doctors.countByActiveTrue());
        m.put("staffCount", staff.count());
        List<Payment> todayPay = payments.findByPaidAtBetweenOrderByPaidAtDesc(today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        m.put("todayRevenue", todayPay.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        List<Invoice> pending = invoices.findByStatusIn(List.of(PaymentStatus.PENDING, PaymentStatus.PARTIALLY_PAID));
        m.put("pendingPayments", pending.stream().map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
        m.put("pendingInvoiceCount", pending.size());

        // charts over the selected period
        List<Appointment> appts = appointments.findByAppointmentDateBetween(from, today.plusDays(0));
        Map<String, Long> apptTrend = new LinkedHashMap<>();
        Map<String, Long> regTrend = new LinkedHashMap<>();
        Map<String, BigDecimal> revTrend = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            apptTrend.put(d.format(D), 0L);
            regTrend.put(d.format(D), 0L);
            revTrend.put(d.format(D), BigDecimal.ZERO);
        }
        appts.forEach(a -> apptTrend.computeIfPresent(a.getAppointmentDate().format(D), (k, v) -> v + 1));
        patients.findByRegisteredAtBetween(from.atStartOfDay(), today.plusDays(1).atStartOfDay())
                .forEach(p -> regTrend.computeIfPresent(p.getRegisteredAt().toLocalDate().format(D), (k, v) -> v + 1));
        payments.findByPaidAtBetweenOrderByPaidAtDesc(from.atStartOfDay(), today.plusDays(1).atStartOfDay())
                .forEach(p -> revTrend.computeIfPresent(p.getPaidAt().toLocalDate().format(D), (k, v) -> v.add(p.getAmount())));
        m.put("apptTrend", apptTrend);
        m.put("regTrend", regTrend);
        m.put("revTrend", revTrend);
        Map<String, Long> deptSummary = appointments.findByAppointmentDateBetween(from, today.plusDays(30)).stream()
                .collect(Collectors.groupingBy(a -> a.getDepartment().getName(), TreeMap::new, Collectors.counting()));
        m.put("deptSummary", deptSummary);
        // largest value, used to scale the little bars (Thymeleaf's #aggregates has no max())
        m.put("deptMax", deptSummary.values().stream().mapToLong(Long::longValue).max().orElse(1L));
        m.put("days", days);

        m.put("upcoming", appointments.findByAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(today, OPEN, PageRequest.of(0, 6)));
        m.put("recentPatients", patients.findTop6ByOrderByRegisteredAtDesc());
        m.put("lowStock", medicines.findByActiveTrueOrderByNameAsc().stream().filter(Medicine::isLowStock).limit(5).collect(Collectors.toList()));
        m.put("expiredBatches", batches.findByQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(0, today.plusDays(30)).size());
        m.put("pendingLab", labRequests.countByStatus(LabStatus.REQUESTED) + labRequests.countByStatus(LabStatus.IN_PROGRESS));
        m.put("pendingAppointments", appointments.countByStatus(AppointmentStatus.PENDING));
        m.put("activeAdmissions", admissions.countByStatus(AdmissionStatus.ACTIVE));
        m.put("activities", auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 6)).getContent());
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> doctor() {
        Doctor d = currentUser.getDoctor();
        LocalDate today = LocalDate.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("doctor", d);
        List<Appointment> todays = appointments.findByDoctorIdAndAppointmentDateOrderByAppointmentTimeAsc(d.getId(), today);
        m.put("todayAppointments", todays);
        m.put("queue", todays.stream().filter(a -> a.isCheckedIn() && a.getStatus() == AppointmentStatus.CONFIRMED).collect(Collectors.toList()));
        m.put("pendingConsultations", todays.stream().filter(a -> a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.PENDING).count());
        m.put("completedToday", todays.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count());
        m.put("upcoming", appointments.findByDoctorIdAndAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(
                d.getId(), today.plusDays(1), OPEN).stream().limit(8).collect(Collectors.toList()));
        m.put("recentConsultations", consultations.findTop5ByDoctorIdOrderByCreatedAtDesc(d.getId()));
        m.put("pendingReviews", labRequests.pendingReview(d.getId()));
        m.put("inpatients", admissions.findByDoctorIdAndStatus(d.getId(), AdmissionStatus.ACTIVE));
        m.put("totalPatientsTreated", appointments.countByDoctorIdAndStatus(d.getId(), AppointmentStatus.COMPLETED));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> receptionist() {
        LocalDate today = LocalDate.now();
        Map<String, Object> m = new LinkedHashMap<>();
        List<Appointment> todays = appointments.findByAppointmentDateOrderByAppointmentTimeAsc(today);
        m.put("todayAppointments", todays);
        m.put("waiting", todays.stream().filter(a -> !a.isCheckedIn() && (a.getStatus() == AppointmentStatus.CONFIRMED || a.getStatus() == AppointmentStatus.PENDING)).collect(Collectors.toList()));
        m.put("checkedIn", todays.stream().filter(a -> a.isCheckedIn() && a.getStatus() != AppointmentStatus.COMPLETED).count());
        m.put("pendingRequests", appointments.countByStatus(AppointmentStatus.PENDING));
        m.put("newPatients", patients.findTop6ByOrderByRegisteredAtDesc());
        m.put("pendingBills", invoices.findByStatusInOrderByCreatedAtDesc(List.of(PaymentStatus.PENDING, PaymentStatus.PARTIALLY_PAID), PageRequest.of(0, 6)));
        m.put("bedsAvailable", beds.countByStatus(BedStatus.AVAILABLE));
        m.put("activeAdmissions", admissions.countByStatus(AdmissionStatus.ACTIVE));
        return m;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> patient() {
        Patient p = currentUser.getPatient();
        LocalDate today = LocalDate.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("patient", p);
        List<Appointment> up = appointments.findByPatientIdAndAppointmentDateGreaterThanEqualAndStatusInOrderByAppointmentDateAscAppointmentTimeAsc(p.getId(), today, OPEN);
        m.put("upcoming", up);
        m.put("next", up.isEmpty() ? null : up.get(0));
        m.put("previous", appointments.findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(p.getId()).stream()
                .filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).limit(4).collect(Collectors.toList()));
        m.put("prescriptions", prescriptions.findByPatientIdOrderByCreatedAtDesc(p.getId()).stream().limit(4).collect(Collectors.toList()));
        m.put("labReports", labRequests.findByPatientIdOrderByRequestedAtDesc(p.getId()).stream()
                .filter(r -> r.getResult() != null && r.getResult().isReviewed()).limit(4).collect(Collectors.toList()));
        List<Invoice> bills = invoices.findByPatientIdOrderByCreatedAtDesc(p.getId());
        m.put("bills", bills.stream().limit(4).collect(Collectors.toList()));
        m.put("outstanding", bills.stream().filter(i -> i.getStatus() == PaymentStatus.PENDING || i.getStatus() == PaymentStatus.PARTIALLY_PAID)
                .map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
        return m;
    }
}
