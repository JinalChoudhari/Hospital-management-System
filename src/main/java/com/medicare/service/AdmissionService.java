package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.*;

@Service
public class AdmissionService {
    private final AdmissionRepository admissions;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final BedRepository beds;
    private final RoomRepository rooms;
    private final BillingService billing;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;

    public AdmissionService(AdmissionRepository admissions, PatientRepository patients, DoctorRepository doctors,
                            BedRepository beds, RoomRepository rooms, BillingService billing,
                            NotificationService notifications, AuditService audit, CurrentUserService currentUser) {
        this.admissions = admissions;
        this.patients = patients;
        this.doctors = doctors;
        this.beds = beds;
        this.rooms = rooms;
        this.billing = billing;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Page<Admission> list(AdmissionStatus status, Pageable pageable) { return admissions.filter(status, pageable); }

    @Transactional(readOnly = true)
    public Admission get(Long id) {
        return admissions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Admission not found"));
    }

    @Transactional(readOnly = true)
    public Admission getAuthorized(Long id) {
        Admission a = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT) throw new AccessDeniedException("Not allowed");
        if (u.getRole() == Role.DOCTOR && !a.getDoctor().getUser().getId().equals(u.getId())) throw new AccessDeniedException("Not your admission");
        return a;
    }

    @Transactional
    public Admission admit(AdmissionForm f) {
        Patient patient = patients.findById(f.getPatientId()).orElseThrow(() -> new BusinessException("Patient not found"));
        if (!patient.isActive()) throw new BusinessException("This patient record is inactive.");
        if (admissions.existsByPatientIdAndStatus(patient.getId(), AdmissionStatus.ACTIVE))
            throw new BusinessException(patient.getFullName() + " already has an active admission.");
        Doctor doctor = doctors.findById(f.getDoctorId()).orElseThrow(() -> new BusinessException("Doctor not found"));
        Bed bed = beds.findByIdForUpdate(f.getBedId()).orElseThrow(() -> new BusinessException("Bed not found"));
        if (bed.getStatus() == BedStatus.OCCUPIED || admissions.findByBedIdAndStatus(bed.getId(), AdmissionStatus.ACTIVE).isPresent())
            throw new BusinessException("Bed " + bed.getLabel() + " is already occupied.");
        if (bed.getStatus() == BedStatus.MAINTENANCE) throw new BusinessException("Bed " + bed.getLabel() + " is under maintenance.");

        Admission a = new Admission();
        a.setPatient(patient);
        a.setDoctor(doctor);
        a.setBed(bed);
        a.setReason(f.getReason());
        a.setNursingAssignment(f.getNursingAssignment());
        a.setTreatmentStatus("Admitted");
        admissions.save(a);
        a.setAdmissionCode(String.format("ADM%06d", a.getId()));
        bed.setStatus(BedStatus.OCCUPIED);

        String link = "/admissions/" + a.getId();
        notifications.notifyDoctor(doctor, "Patient admitted under your care", patient.getFullName() + " admitted to bed " + bed.getLabel() + ".", NotificationType.ADMISSION, link);
        notifications.notifyPatient(patient, "You have been admitted", "Admission " + a.getAdmissionCode() + " - bed " + bed.getLabel() + ".", NotificationType.ADMISSION, "/portal/records");
        notifications.notifyRole(Role.ADMIN, "New admission", patient.getFullName() + " admitted to " + bed.getLabel() + " (" + a.getAdmissionCode() + ").", NotificationType.ADMISSION, link);
        audit.log("PATIENT_ADMITTED", "Admission", a.getId(), a.getAdmissionCode() + " bed " + bed.getLabel());
        return a;
    }

    @Transactional
    public void updateProgress(Long id, String treatmentStatus, String nursing) {
        Admission a = getAuthorized(id);
        if (a.getStatus() != AdmissionStatus.ACTIVE) throw new BusinessException("Only active admissions can be updated.");
        a.setTreatmentStatus(treatmentStatus);
        a.setNursingAssignment(nursing);
        audit.log("ADMISSION_UPDATED", "Admission", a.getId(), treatmentStatus);
    }

    @Transactional
    public void discharge(Long id, String summary) {
        Admission a = getAuthorized(id);
        if (a.getStatus() != AdmissionStatus.ACTIVE) throw new BusinessException("This admission is already closed.");
        if (summary == null || summary.isBlank()) throw new BusinessException("A discharge summary is required.");
        a.setDischargeSummary(summary);
        a.setDischargedAt(LocalDateTime.now());
        a.setStatus(AdmissionStatus.DISCHARGED);
        a.setTreatmentStatus("Discharged");
        Bed bed = a.getBed();
        bed.setStatus(BedStatus.AVAILABLE);

        BigDecimal rate = bed.getRoom().getDailyRate();
        if (rate.signum() > 0) {
            long hours = Math.max(1, ChronoUnit.HOURS.between(a.getAdmittedAt(), a.getDischargedAt()));
            int days = (int) Math.max(1, (hours + 23) / 24);
            billing.addCharge(a.getPatient(), "Room charges - " + bed.getRoom().getType() + " room " + bed.getRoom().getRoomNumber() + " (" + days + " day(s))",
                    ChargeType.ROOM, days, rate);
        }
        notifications.notifyPatient(a.getPatient(), "Discharge summary available", "You were discharged. Your discharge summary is ready.", NotificationType.ADMISSION, "/portal/records");
        notifications.notifyRole(Role.RECEPTIONIST, "Bed available", "Bed " + bed.getLabel() + " is available after discharge of " + a.getPatient().getFullName() + ".", NotificationType.ADMISSION, "/admissions/beds");
        notifications.notifyRole(Role.ADMIN, "Patient discharged", a.getPatient().getFullName() + " discharged; bed " + bed.getLabel() + " released.", NotificationType.ADMISSION, "/admissions/" + a.getId());
        audit.log("PATIENT_DISCHARGED", "Admission", a.getId(), a.getAdmissionCode());
    }

    @Transactional
    public void cancel(Long id) {
        Admission a = get(id);
        if (a.getStatus() != AdmissionStatus.ACTIVE) throw new BusinessException("Only active admissions can be cancelled.");
        a.setStatus(AdmissionStatus.CANCELLED);
        a.setDischargedAt(LocalDateTime.now());
        a.getBed().setStatus(BedStatus.AVAILABLE);
        audit.log("ADMISSION_CANCELLED", "Admission", a.getId(), a.getAdmissionCode());
    }

    // ------------------------------------------------ rooms and beds
    @Transactional(readOnly = true)
    public List<Room> rooms() { return rooms.findAllByOrderByRoomNumberAsc(); }

    /** Map bedId -> active admission, used by the bed map. */
    @Transactional(readOnly = true)
    public Map<Long, Admission> activeByBed() {
        return admissions.findByStatusOrderByAdmittedAtDesc(AdmissionStatus.ACTIVE).stream()
                .collect(Collectors.toMap(a -> a.getBed().getId(), a -> a, (x, y) -> x));
    }

    @Transactional(readOnly = true)
    public List<Bed> availableBeds() { return beds.findByStatusOrderByRoomRoomNumberAscBedNumberAsc(BedStatus.AVAILABLE); }

    @Transactional
    public void addRoom(String number, String ward, RoomType type, BigDecimal rate, int bedCount) {
        if (number == null || number.isBlank()) throw new BusinessException("Room number is required.");
        if (rooms.existsByRoomNumberIgnoreCase(number.trim())) throw new BusinessException("Room " + number + " already exists.");
        if (rate == null || rate.signum() < 0) throw new BusinessException("Daily rate must be zero or more.");
        Room r = new Room();
        r.setRoomNumber(number.trim());
        r.setWard(ward);
        r.setType(type);
        r.setDailyRate(rate);
        rooms.save(r);
        for (int i = 1; i <= Math.min(Math.max(bedCount, 0), 20); i++) {
            Bed b = new Bed();
            b.setRoom(r);
            b.setBedNumber("B" + i);
            beds.save(b);
        }
        audit.log("ROOM_CREATED", "Room", r.getId(), r.getRoomNumber());
    }

    @Transactional
    public void addBed(Long roomId, String bedNumber) {
        Room r = rooms.findById(roomId).orElseThrow(() -> new BusinessException("Room not found"));
        if (bedNumber == null || bedNumber.isBlank()) throw new BusinessException("Bed number is required.");
        if (beds.existsByRoomIdAndBedNumberIgnoreCase(roomId, bedNumber.trim())) throw new BusinessException("That bed already exists in this room.");
        Bed b = new Bed();
        b.setRoom(r);
        b.setBedNumber(bedNumber.trim());
        beds.save(b);
        audit.log("BED_CREATED", "Bed", b.getId(), b.getLabel());
    }

    @Transactional
    public void setBedStatus(Long bedId, BedStatus status) {
        Bed b = beds.findByIdForUpdate(bedId).orElseThrow(() -> new BusinessException("Bed not found"));
        if (b.getStatus() == BedStatus.OCCUPIED || status == BedStatus.OCCUPIED)
            throw new BusinessException("Occupied status is controlled by admissions and discharges.");
        b.setStatus(status);
        audit.log("BED_STATUS", "Bed", b.getId(), b.getLabel() + " -> " + status);
    }

    @Transactional(readOnly = true)
    public List<Admission> activeForDoctor(Long doctorId) {
        return admissions.findByDoctorIdAndStatus(doctorId, AdmissionStatus.ACTIVE);
    }

}
