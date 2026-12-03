package com.medicare.controller;

import com.medicare.entity.Patient;
import com.medicare.repository.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;

/** Loads the history tabs of a patient profile (appointments, records, prescriptions, labs, billing, admissions). */
@Component
public class PatientProfileLoader {
    private final AppointmentRepository appointments;
    private final ConsultationRepository consultations;
    private final PrescriptionRepository prescriptions;
    private final LabRequestRepository labs;
    private final InvoiceRepository invoices;
    private final AdmissionRepository admissions;

    public PatientProfileLoader(AppointmentRepository appointments, ConsultationRepository consultations,
                                PrescriptionRepository prescriptions, LabRequestRepository labs,
                                InvoiceRepository invoices, AdmissionRepository admissions) {
        this.appointments = appointments;
        this.consultations = consultations;
        this.prescriptions = prescriptions;
        this.labs = labs;
        this.invoices = invoices;
        this.admissions = admissions;
    }

    @Transactional(readOnly = true)
    public void load(Patient p, boolean clinical, boolean billing, Model model) {
        model.addAttribute("appointments", appointments.findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(p.getId()));
        model.addAttribute("admissions", admissions.findByPatientIdOrderByAdmittedAtDesc(p.getId()));
        if (clinical) {
            model.addAttribute("consultations", consultations.findByPatientIdOrderByCreatedAtDesc(p.getId()));
            model.addAttribute("prescriptions", prescriptions.findByPatientIdOrderByCreatedAtDesc(p.getId()));
            model.addAttribute("labRequests", labs.findByPatientIdOrderByRequestedAtDesc(p.getId()));
        }
        if (billing) model.addAttribute("invoices", invoices.findByPatientIdOrderByCreatedAtDesc(p.getId()));
    }
}
