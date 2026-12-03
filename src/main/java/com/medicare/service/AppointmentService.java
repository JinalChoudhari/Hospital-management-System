package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;

@Service
public class AppointmentService {
    private static final List<AppointmentStatus> ACTIVE_STATUSES =
            List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED, AppointmentStatus.COMPLETED);
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final AppointmentRepository appointments;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final DepartmentRepository departments;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;
    private final SettingService settings;

    public AppointmentService(AppointmentRepository appointments, PatientRepository patients, DoctorRepository doctors,
                              DepartmentRepository departments, NotificationService notifications, AuditService audit,
                              CurrentUserService currentUser, SettingService settings) {
        this.appointments = appointments;
        this.patients = patients;
        this.doctors = doctors;
        this.departments = departments;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public Appointment get(Long id) {
        return appointments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
    }

    /** Appointment visible to the current user (patients: own, doctors: own). */
    @Transactional(readOnly = true)
    public Appointment getAuthorized(Long id) {
        Appointment a = get(id);
        assertVisible(a);
        return a;
    }

    private void assertVisible(Appointment a) {
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT && (a.getPatient().getUser() == null || !a.getPatient().getUser().getId().equals(u.getId())))
            throw new AccessDeniedException("Not your appointment");
        if (u.getRole() == Role.DOCTOR && !a.getDoctor().getUser().getId().equals(u.getId()))
            throw new AccessDeniedException("Not your appointment");
    }

    /** Free time slots for a doctor on a date (generated from the doctor's working hours). */
    @Transactional(readOnly = true)
    public List<LocalTime> availableSlots(Long doctorId, LocalDate date, Long excludeAppointmentId) {
        Doctor d = doctors.findById(doctorId).orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        List<LocalTime> slots = new ArrayList<>();
        if (!d.isActive() || d.getAvailability() == DoctorAvailability.ON_LEAVE) return slots;
        if (date.isBefore(LocalDate.now()) || date.isAfter(LocalDate.now().plusDays(settings.bookingDaysAhead()))) return slots;
        String dow = date.getDayOfWeek().name().substring(0, 3);
        if (!d.getDayList().contains(dow)) return slots;
        Set<LocalTime> taken = appointments.findByDoctorIdAndAppointmentDateAndStatusIn(doctorId, date, ACTIVE_STATUSES).stream()
                .filter(a -> excludeAppointmentId == null || !a.getId().equals(excludeAppointmentId))
                .map(Appointment::getAppointmentTime).collect(Collectors.toSet());
        LocalTime t = d.getStartTime();
        int step = Math.max(10, d.getSlotMinutes());
        while (!t.plusMinutes(step).isAfter(d.getEndTime()) && t.plusMinutes(step).isAfter(t)) {
            boolean past = date.equals(LocalDate.now()) && t.isBefore(LocalTime.now());
            if (!taken.contains(t) && !past) slots.add(t);
            t = t.plusMinutes(step);
        }
        return slots;
    }

    @Transactional
    public Appointment book(AppointmentForm f) {
        User actor = currentUser.getUser();
        Patient patient = actor.getRole() == Role.PATIENT
                ? currentUser.getPatient()
                : patients.findById(f.getPatientId()).orElseThrow(() -> new BusinessException("Patient not found"));
        if (!patient.isActive()) throw new BusinessException("This patient record is inactive.");
        // lock the doctor row so two people cannot take the same slot at the same moment
        Doctor doctor = doctors.findByIdForUpdate(f.getDoctorId()).orElseThrow(() -> new BusinessException("Doctor not found"));
        Department dept = departments.findById(f.getDepartmentId()).orElseThrow(() -> new BusinessException("Department not found"));
        if (!doctor.getDepartment().getId().equals(dept.getId()))
            throw new BusinessException("The selected doctor does not belong to that department.");
        LocalTime time = parseTime(f.getTime());
        ensureSlotFree(doctor, f.getDate(), time, null);

        Appointment a = new Appointment();
        a.setPatient(patient);
        a.setDoctor(doctor);
        a.setDepartment(dept);
        a.setAppointmentDate(f.getDate());
        a.setAppointmentTime(time);
        a.setReason(f.getReason());
        a.setNotes(f.getNotes());
        a.setCreatedBy(currentUser.actorName());
        a.setStatus(actor.getRole() == Role.PATIENT ? AppointmentStatus.PENDING : AppointmentStatus.CONFIRMED);
        appointments.save(a);
        a.setAppointmentCode(String.format("APT%06d", a.getId()));

        String when = when(a);
        notifications.notifyDoctor(doctor, "New appointment", patient.getFullName() + " - " + when, NotificationType.APPOINTMENT, "/appointments?open=" + a.getId() + "&date=" + a.getAppointmentDate());
        notifications.notifyPatient(patient, a.getStatus() == AppointmentStatus.CONFIRMED ? "Appointment confirmed" : "Appointment requested",
                "With " + doctor.getName() + " on " + when + (a.getStatus() == AppointmentStatus.PENDING ? " - awaiting confirmation." : "."),
                NotificationType.APPOINTMENT, "/portal/appointments");
        if (actor.getRole() == Role.PATIENT)
            notifications.notifyRole(Role.RECEPTIONIST, "Appointment request", patient.getFullName() + " requested " + doctor.getName() + " on " + when + ".",
                    NotificationType.APPOINTMENT, "/appointments?open=" + a.getId() + "&date=" + a.getAppointmentDate());
        audit.log("APPOINTMENT_BOOKED", "Appointment", a.getId(), a.getAppointmentCode() + " " + when);
        return a;
    }

    @Transactional
    public void confirm(Long id) {
        Appointment a = get(id);
        assertStaffOrOwnDoctor(a);
        if (a.getStatus() != AppointmentStatus.PENDING) throw new BusinessException("Only pending appointments can be confirmed.");
        a.setStatus(AppointmentStatus.CONFIRMED);
        notifyBoth(a, "Appointment confirmed", "Appointment on " + when(a) + " is confirmed.");
        audit.log("APPOINTMENT_CONFIRMED", "Appointment", a.getId(), a.getAppointmentCode());
    }

    @Transactional
    public void cancel(Long id) {
        Appointment a = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT) assertVisible(a); else assertStaffOrOwnDoctor(a);
        if (a.getStatus() == AppointmentStatus.COMPLETED || a.getStatus() == AppointmentStatus.CANCELLED)
            throw new BusinessException("This appointment can no longer be cancelled.");
        a.setStatus(AppointmentStatus.CANCELLED);
        notifyBoth(a, "Appointment cancelled", "Appointment on " + when(a) + " was cancelled.");
        audit.log("APPOINTMENT_CANCELLED", "Appointment", a.getId(), a.getAppointmentCode());
    }

    @Transactional
    public void complete(Long id) {
        Appointment a = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.RECEPTIONIST || u.getRole() == Role.PATIENT) throw new AccessDeniedException("Not allowed");
        assertStaffOrOwnDoctor(a);
        if (a.getStatus() != AppointmentStatus.CONFIRMED && a.getStatus() != AppointmentStatus.PENDING)
            throw new BusinessException("Only open appointments can be completed.");
        a.setStatus(AppointmentStatus.COMPLETED);
        audit.log("APPOINTMENT_COMPLETED", "Appointment", a.getId(), a.getAppointmentCode());
    }

    @Transactional
    public void checkIn(Long id) {
        Appointment a = get(id);
        if (a.getStatus() == AppointmentStatus.PENDING) a.setStatus(AppointmentStatus.CONFIRMED);
        if (a.getStatus() != AppointmentStatus.CONFIRMED) throw new BusinessException("Only confirmed appointments can be checked in.");
        a.setCheckedIn(true);
        notifications.notifyDoctor(a.getDoctor(), "Patient checked in", a.getPatient().getFullName() + " has arrived for the " +
                a.getAppointmentTime().format(TIME_FMT) + " appointment.", NotificationType.APPOINTMENT,
                "/appointments?open=" + a.getId() + "&date=" + a.getAppointmentDate());
        audit.log("APPOINTMENT_CHECKED_IN", "Appointment", a.getId(), a.getAppointmentCode());
    }

    @Transactional
    public void reschedule(Long id, LocalDate date, String timeText) {
        Appointment a = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT) assertVisible(a); else assertStaffOrOwnDoctor(a);
        if (a.getStatus() == AppointmentStatus.COMPLETED || a.getStatus() == AppointmentStatus.CANCELLED)
            throw new BusinessException("This appointment can no longer be rescheduled.");
        Doctor doctor = doctors.findByIdForUpdate(a.getDoctor().getId()).orElseThrow();
        LocalTime time = parseTime(timeText);
        ensureSlotFree(doctor, date, time, a.getId());
        a.setAppointmentDate(date);
        a.setAppointmentTime(time);
        a.setReminderSent(false);
        a.setCheckedIn(false);
        if (u.getRole() == Role.PATIENT) a.setStatus(AppointmentStatus.PENDING);
        notifyBoth(a, "Appointment rescheduled", "Appointment moved to " + when(a) + ".");
        audit.log("APPOINTMENT_RESCHEDULED", "Appointment", a.getId(), a.getAppointmentCode() + " -> " + when(a));
    }

    @Transactional(readOnly = true)
    public List<Appointment> calendar(LocalDate from, LocalDate to, Long doctorId, Long deptId) {
        User u = currentUser.getUser();
        Long doc = doctorId;
        Long patient = null;
        if (u.getRole() == Role.DOCTOR) doc = currentUser.getDoctor().getId();
        if (u.getRole() == Role.PATIENT) patient = currentUser.getPatient().getId();
        return appointments.findForCalendar(from, to, doc, deptId, patient);
    }

    // ------------------------------------------------------------------ helpers
    private void ensureSlotFree(Doctor doctor, LocalDate date, LocalTime time, Long excludeId) {
        if (date == null) throw new BusinessException("Select a date.");
        if (date.isBefore(LocalDate.now())) throw new BusinessException("Appointments cannot be booked in the past.");
        if (date.isAfter(LocalDate.now().plusDays(settings.bookingDaysAhead())))
            throw new BusinessException("Appointments can only be booked up to " + settings.bookingDaysAhead() + " days ahead.");
        if (!availableSlots(doctor.getId(), date, excludeId).contains(time))
            throw new BusinessException("That time slot is not available for " + doctor.getName() + ". Please pick another slot.");
    }

    private LocalTime parseTime(String text) {
        try { return LocalTime.parse(text); } catch (Exception e) { throw new BusinessException("Invalid time slot."); }
    }

    private void assertStaffOrOwnDoctor(Appointment a) {
        User u = currentUser.getUser();
        if (u.getRole() == Role.DOCTOR && !a.getDoctor().getUser().getId().equals(u.getId()))
            throw new AccessDeniedException("Not your appointment");
        if (u.getRole() == Role.PATIENT) throw new AccessDeniedException("Not allowed");
    }

    private void notifyBoth(Appointment a, String title, String msg) {
        String text = a.getPatient().getFullName() + ": " + msg;
        notifications.notifyPatient(a.getPatient(), title, msg, NotificationType.APPOINTMENT, "/portal/appointments");
        notifications.notifyDoctor(a.getDoctor(), title, text, NotificationType.APPOINTMENT,
                "/appointments?open=" + a.getId() + "&date=" + a.getAppointmentDate());
    }

    public static String when(Appointment a) {
        return a.getAppointmentDate().format(DAY_FMT) + " at " + a.getAppointmentTime().format(TIME_FMT);
    }

    /** Headline numbers for the appointment page (respects the signed-in role). */
    @Transactional(readOnly = true)
    public Map<String, Long> summary() {
        LocalDate today = LocalDate.now();
        List<Appointment> month = calendar(today.withDayOfMonth(1), today.plusDays(60), null, null);
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("today", month.stream().filter(a -> a.getAppointmentDate().equals(today) && a.getStatus() != AppointmentStatus.CANCELLED).count());
        m.put("upcoming", month.stream().filter(a -> !a.getAppointmentDate().isBefore(today)
                && (a.getStatus() == AppointmentStatus.PENDING || a.getStatus() == AppointmentStatus.CONFIRMED)).count());
        m.put("completed", month.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED && a.getAppointmentDate().getMonth() == today.getMonth()).count());
        m.put("cancelled", month.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED && a.getAppointmentDate().getMonth() == today.getMonth()).count());
        return m;
    }

}
