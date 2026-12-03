package com.medicare.service;

import com.medicare.entity.*;
import com.medicare.enums.AdmissionStatus;
import com.medicare.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/** Read-only data for the patient portal. Everything is limited to the signed-in patient. */
@Service
public class PortalService {
    private final CurrentUserService currentUser;
    private final AppointmentRepository appointments;
    private final ConsultationRepository consultations;
    private final AdmissionRepository admissions;
    private final PrescriptionRepository prescriptions;
    private final LabRequestRepository labs;
    private final InvoiceRepository invoices;

    public PortalService(CurrentUserService currentUser, AppointmentRepository appointments, ConsultationRepository consultations,
                         AdmissionRepository admissions, PrescriptionRepository prescriptions, LabRequestRepository labs,
                         InvoiceRepository invoices) {
        this.currentUser = currentUser;
        this.appointments = appointments;
        this.consultations = consultations;
        this.admissions = admissions;
        this.prescriptions = prescriptions;
        this.labs = labs;
        this.invoices = invoices;
    }

    @Transactional(readOnly = true)
    public List<Appointment> appointments() {
        return appointments.findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(currentUser.getPatient().getId());
    }

    @Transactional(readOnly = true)
    public List<Consultation> consultations() {
        return consultations.findByPatientIdOrderByCreatedAtDesc(currentUser.getPatient().getId());
    }

    @Transactional(readOnly = true)
    public List<Admission> admissions() {
        return admissions.findByPatientIdOrderByAdmittedAtDesc(currentUser.getPatient().getId());
    }

    @Transactional(readOnly = true)
    public List<Prescription> prescriptions() {
        return prescriptions.findByPatientIdOrderByCreatedAtDesc(currentUser.getPatient().getId());
    }

    /** Patients only see lab reports after the doctor has reviewed them. */
    @Transactional(readOnly = true)
    public List<LabRequest> labReports() {
        return labs.findByPatientIdOrderByRequestedAtDesc(currentUser.getPatient().getId()).stream()
                .filter(r -> r.getResult() != null && r.getResult().isReviewed()).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<LabRequest> pendingLabs() {
        return labs.findByPatientIdOrderByRequestedAtDesc(currentUser.getPatient().getId()).stream()
                .filter(r -> r.getResult() == null || !r.getResult().isReviewed()).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Invoice> invoices() {
        return invoices.findByPatientIdOrderByCreatedAtDesc(currentUser.getPatient().getId());
    }
}
