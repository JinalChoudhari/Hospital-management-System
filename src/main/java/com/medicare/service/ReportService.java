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

/** Builds the data for the Reports page (date-range filtered) and CSV exports. */
@Service
public class ReportService {
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd MMM");

    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final AdmissionRepository admissions;
    private final BedRepository beds;
    private final MedicineRepository medicines;
    private final MedicineBatchRepository batches;
    private final LabRequestRepository labRequests;
    private final InvoiceRepository invoices;
    private final PaymentRepository payments;

    public ReportService(PatientRepository patients, AppointmentRepository appointments, AdmissionRepository admissions,
                         BedRepository beds, MedicineRepository medicines, MedicineBatchRepository batches,
                         LabRequestRepository labRequests, InvoiceRepository invoices, PaymentRepository payments) {
        this.patients = patients;
        this.appointments = appointments;
        this.admissions = admissions;
        this.beds = beds;
        this.medicines = medicines;
        this.batches = batches;
        this.labRequests = labRequests;
        this.invoices = invoices;
        this.payments = payments;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> build(LocalDate from, LocalDate to) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay().minusNanos(1);
        Map<String, Object> m = new LinkedHashMap<>();

        // patient registrations per day
        List<Patient> regs = patients.findByRegisteredAtBetween(start, end);
        m.put("registrations", perDay(from, to, regs.stream().map(p -> p.getRegisteredAt().toLocalDate()).collect(Collectors.toList())));
        m.put("registrationTotal", regs.size());

        // appointments
        List<Appointment> appts = appointments.findByAppointmentDateBetween(from, to);
        m.put("appointmentTotal", appts.size());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (AppointmentStatus s : AppointmentStatus.values()) byStatus.put(s.name(), 0L);
        appts.forEach(a -> byStatus.merge(a.getStatus().name(), 1L, Long::sum));
        m.put("appointmentsByStatus", byStatus);
        m.put("appointmentsPerDay", perDay(from, to, appts.stream().map(Appointment::getAppointmentDate).collect(Collectors.toList())));
        m.put("appointmentsByDoctor", appts.stream().collect(Collectors.groupingBy(a -> a.getDoctor().getName(), TreeMap::new, Collectors.counting())));
        m.put("appointmentsByDepartment", appts.stream().collect(Collectors.groupingBy(a -> a.getDepartment().getName(), TreeMap::new, Collectors.counting())));
        Map<String, Long> patientsByDept = new TreeMap<>();
        appts.stream().collect(Collectors.groupingBy(a -> a.getDepartment().getName(),
                Collectors.mapping(a -> a.getPatient().getId(), Collectors.toSet())))
                .forEach((k, v) -> patientsByDept.put(k, (long) v.size()));
        m.put("patientsByDepartment", patientsByDept);

        // admissions
        m.put("admissionsList", admissions.findByAdmittedAtBetween(start, end));
        m.put("dischargeCount", admissions.findByDischargedAtBetween(start, end).stream().filter(a -> a.getStatus() == AdmissionStatus.DISCHARGED).count());
        Map<String, Long> bedStats = new LinkedHashMap<>();
        for (BedStatus s : BedStatus.values()) bedStats.put(s.name(), beds.countByStatus(s));
        m.put("bedStats", bedStats);

        // pharmacy (current state)
        m.put("lowStock", medicines.findByActiveTrueOrderByNameAsc().stream().filter(Medicine::isLowStock).collect(Collectors.toList()));
        m.put("expiring", batches.findByQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(0, LocalDate.now().plusDays(90)));

        // laboratory
        List<LabRequest> labs = labRequests.findByRequestedAtBetween(start, end);
        Map<String, Long> labStatus = new LinkedHashMap<>();
        for (LabStatus s : LabStatus.values()) labStatus.put(s.name(), 0L);
        labs.forEach(l -> labStatus.merge(l.getStatus().name(), 1L, Long::sum));
        m.put("labByStatus", labStatus);
        m.put("labTotal", labs.size());

        // revenue
        List<Payment> pays = payments.findByPaidAtBetweenOrderByPaidAtDesc(start, end);
        BigDecimal collected = pays.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        m.put("collected", collected);
        m.put("payments", pays);
        Map<String, BigDecimal> revPerDay = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to) && revPerDay.size() < 366; d = d.plusDays(1)) revPerDay.put(d.format(D), BigDecimal.ZERO);
        pays.forEach(p -> revPerDay.merge(p.getPaidAt().toLocalDate().format(D), p.getAmount(), BigDecimal::add));
        m.put("revenuePerDay", revPerDay);
        List<Invoice> invs = invoices.findByCreatedAtBetween(start, end);
        m.put("invoiceCount", invs.size());
        m.put("invoiced", invs.stream().filter(i -> i.getStatus() != PaymentStatus.VOID).map(Invoice::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add));
        List<Invoice> pending = invoices.findByStatusIn(List.of(PaymentStatus.PENDING, PaymentStatus.PARTIALLY_PAID));
        m.put("pendingInvoices", pending);
        m.put("outstanding", pending.stream().map(Invoice::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
        return m;
    }

    private Map<String, Long> perDay(LocalDate from, LocalDate to, List<LocalDate> dates) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to) && out.size() < 366; d = d.plusDays(1)) out.put(d.format(D), 0L);
        dates.forEach(d -> out.computeIfPresent(d.format(D), (k, v) -> v + 1));
        return out;
    }

    // ------------------------------------------------ CSV
    @Transactional(readOnly = true)
    public String appointmentsCsv(LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder("Code,Date,Time,Patient,Doctor,Department,Status,Reason\n");
        for (Appointment a : appointments.findByAppointmentDateBetween(from, to)) {
            sb.append(csv(a.getAppointmentCode())).append(',').append(a.getAppointmentDate()).append(',').append(a.getAppointmentTime()).append(',')
              .append(csv(a.getPatient().getFullName())).append(',').append(csv(a.getDoctor().getName())).append(',')
              .append(csv(a.getDepartment().getName())).append(',').append(a.getStatus()).append(',').append(csv(a.getReason())).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public String paymentsCsv(LocalDate from, LocalDate to) {
        StringBuilder sb = new StringBuilder("Invoice,Patient,Amount,Method,Reference,Paid at,Recorded by\n");
        for (Payment p : payments.findByPaidAtBetweenOrderByPaidAtDesc(from.atStartOfDay(), to.plusDays(1).atStartOfDay())) {
            sb.append(csv(p.getInvoice().getInvoiceNumber())).append(',').append(csv(p.getInvoice().getPatient().getFullName())).append(',')
              .append(p.getAmount()).append(',').append(p.getMethod()).append(',').append(csv(p.getReference())).append(',')
              .append(p.getPaidAt()).append(',').append(csv(p.getRecordedBy())).append('\n');
        }
        return sb.toString();
    }

    private String csv(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"");
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v; // avoid spreadsheet formula injection
        return "\"" + v + "\"";
    }
}
