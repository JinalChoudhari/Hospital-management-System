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
public class ConsultationService {
    private final ConsultationRepository consultations;
    private final AppointmentRepository appointments;
    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;
    private final LabTestRepository labTests;
    private final LabService labService;
    private final BillingService billing;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;

    public ConsultationService(ConsultationRepository consultations, AppointmentRepository appointments,
                               PrescriptionRepository prescriptions, MedicineRepository medicines, LabTestRepository labTests,
                               LabService labService, BillingService billing, NotificationService notifications,
                               AuditService audit, CurrentUserService currentUser) {
        this.consultations = consultations;
        this.appointments = appointments;
        this.prescriptions = prescriptions;
        this.medicines = medicines;
        this.labTests = labTests;
        this.labService = labService;
        this.billing = billing;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Optional<Consultation> findForAppointment(Long appointmentId) {
        return consultations.findByAppointmentId(appointmentId);
    }

    @Transactional(readOnly = true)
    public Consultation get(Long id) {
        return consultations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
    }

    @Transactional(readOnly = true)
    public Prescription getPrescription(Long id) {
        Prescription p = prescriptions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT && (p.getPatient().getUser() == null || !p.getPatient().getUser().getId().equals(u.getId())))
            throw new AccessDeniedException("Not your prescription");
        if (u.getRole() == Role.RECEPTIONIST) throw new AccessDeniedException("Not allowed");
        if (u.getRole() == Role.DOCTOR && !p.getDoctor().getUser().getId().equals(u.getId())) {
            // other doctors may only view prescriptions of patients they treat
            Doctor me = currentUser.getDoctor();
            if (!appointments.existsByDoctorIdAndPatientId(me.getId(), p.getPatient().getId()))
                throw new AccessDeniedException("Not your patient");
        }
        return p;
    }

    @Transactional
    public Consultation save(ConsultationForm f) {
        Doctor doctor = currentUser.getDoctor();
        Appointment a = appointments.findById(f.getAppointmentId()).orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        if (!a.getDoctor().getId().equals(doctor.getId())) throw new AccessDeniedException("This appointment belongs to another doctor.");
        if (a.getStatus() == AppointmentStatus.CANCELLED) throw new BusinessException("A cancelled appointment cannot have a consultation.");

        Optional<Consultation> existing = consultations.findByAppointmentId(a.getId());
        boolean isNew = existing.isEmpty();
        Consultation c = existing.orElseGet(Consultation::new);
        if (isNew) {
            c.setAppointment(a);
            c.setPatient(a.getPatient());
            c.setDoctor(doctor);
        }
        c.setSymptoms(f.getSymptoms());
        c.setObservations(f.getObservations());
        c.setDiagnosis(f.getDiagnosis());
        c.setTreatmentPlan(f.getTreatmentPlan());
        c.setUpdatedAt(LocalDateTime.now());
        consultations.save(c);

        // prescription (only rows with a medicine name)
        List<PrescriptionItemForm> rows = f.getItems() == null ? List.of() : f.getItems().stream()
                .filter(i -> i.getMedicineName() != null && !i.getMedicineName().isBlank()).toList();
        if (!rows.isEmpty()) {
            Prescription p = new Prescription();
            p.setConsultation(c);
            p.setPatient(a.getPatient());
            p.setDoctor(doctor);
            p.setNotes(f.getPrescriptionNotes());
            for (PrescriptionItemForm r : rows) {
                PrescriptionItem item = new PrescriptionItem();
                item.setPrescription(p);
                item.setMedicineName(r.getMedicineName().trim());
                item.setMedicine(medicines.findByNameIgnoreCase(r.getMedicineName().trim()).orElse(null));
                item.setDosage(r.getDosage());
                item.setFrequency(r.getFrequency());
                item.setDuration(r.getDuration());
                item.setInstructions(r.getInstructions());
                item.setQuantity(Math.max(1, r.getQuantity()));
                p.getItems().add(item);
            }
            prescriptions.save(p);
            notifications.notifyPatient(a.getPatient(), "Prescription generated", "Dr. " + doctor.getName() + " prescribed " + rows.size() + " medicine(s).",
                    NotificationType.PRESCRIPTION, "/prescriptions/" + p.getId());
            notifications.notifyRole(Role.ADMIN, "Prescription ready to dispense", "Prescription for " + a.getPatient().getFullName() + " awaits dispensing.",
                    NotificationType.PRESCRIPTION, "/pharmacy/dispense");
            audit.log("PRESCRIPTION_CREATED", "Prescription", p.getId(), "For " + a.getPatient().getPatientCode());
        }

        // recommended laboratory tests
        if (f.getLabTestIds() != null) {
            for (Long testId : f.getLabTestIds()) {
                LabTest t = labTests.findById(testId).orElse(null);
                if (t != null) labService.createRequest(a.getPatient(), c, doctor, t, f.getLabPriority(), null);
            }
        }

        if (isNew) {
            if (doctor.getConsultationFee().signum() > 0)
                billing.addCharge(a.getPatient(), "Consultation - " + doctor.getName(), ChargeType.CONSULTATION, 1, doctor.getConsultationFee());
            notifications.notifyPatient(a.getPatient(), "Consultation recorded", "Your consultation with " + doctor.getName() + " has been recorded.",
                    NotificationType.APPOINTMENT, "/portal/records");
        }
        a.setStatus(AppointmentStatus.COMPLETED);
        audit.log(isNew ? "CONSULTATION_CREATED" : "CONSULTATION_UPDATED", "Consultation", c.getId(), "Appointment " + a.getAppointmentCode());
        return c;
    }

    @Transactional(readOnly = true)
    public List<Prescription> prescriptionsFor(Long consultationId) {
        return prescriptions.findByConsultationId(consultationId);
    }
}
