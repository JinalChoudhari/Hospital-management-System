package com.medicare.controller;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@Controller
@RequestMapping("/consultations")
@PreAuthorize("hasRole('DOCTOR')")
public class ConsultationController {
    private final ConsultationService consultations;
    private final AppointmentService appointments;
    private final PharmacyService pharmacy;
    private final LabService lab;
    private final CurrentUserService currentUser;
    private final com.medicare.repository.ConsultationRepository consultationRepo;

    public ConsultationController(ConsultationService consultations, AppointmentService appointments, PharmacyService pharmacy,
                                  LabService lab, CurrentUserService currentUser, com.medicare.repository.ConsultationRepository consultationRepo) {
        this.consultations = consultations;
        this.appointments = appointments;
        this.pharmacy = pharmacy;
        this.lab = lab;
        this.currentUser = currentUser;
        this.consultationRepo = consultationRepo;
    }

    /** Today's patient queue for the signed-in doctor. */
    @GetMapping("/queue")
    public String queue(Model model) {
        Doctor d = currentUser.getDoctor();
        LocalDate today = LocalDate.now();
        List<Appointment> todays = appointments.calendar(today, today, d.getId(), null);
        model.addAttribute("queue", todays.stream().filter(a -> a.getStatus() != AppointmentStatus.CANCELLED)
                .sorted(Comparator.comparing((Appointment a) -> a.getStatus() == AppointmentStatus.COMPLETED)
                        .thenComparing(a -> !a.isCheckedIn()).thenComparing(Appointment::getAppointmentTime)).collect(Collectors.toList()));
        model.addAttribute("recent", consultationRepo.findTop5ByDoctorIdOrderByCreatedAtDesc(d.getId()));
        return "consultations/queue";
    }

    @GetMapping("/new")
    public String form(@RequestParam Long appointmentId, Model model) {
        Appointment a = appointments.getAuthorized(appointmentId);
        Optional<Consultation> existing = consultations.findForAppointment(a.getId());
        ConsultationForm f = new ConsultationForm();
        f.setAppointmentId(a.getId());
        existing.ifPresent(c -> {
            f.setSymptoms(c.getSymptoms());
            f.setObservations(c.getObservations());
            f.setDiagnosis(c.getDiagnosis());
            f.setTreatmentPlan(c.getTreatmentPlan());
        });
        if (f.getItems().isEmpty()) f.getItems().add(new PrescriptionItemForm());
        formData(model, a, f, existing.isPresent());
        return "consultations/form";
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("form") ConsultationForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            Appointment a = appointments.getAuthorized(form.getAppointmentId());
            if (form.getItems().isEmpty()) form.getItems().add(new PrescriptionItemForm());
            formData(model, a, form, consultations.findForAppointment(a.getId()).isPresent());
            return "consultations/form";
        }
        Consultation c = consultations.save(form);
        ra.addFlashAttribute("success", "Consultation saved and appointment completed.");
        return "redirect:/consultations/" + c.getId();
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        Consultation c = consultations.get(id);
        if (!c.getDoctor().getId().equals(currentUser.getDoctor().getId()))
            throw new org.springframework.security.access.AccessDeniedException("Not your consultation");
        model.addAttribute("consultation", c);
        model.addAttribute("prescriptions", consultations.prescriptionsFor(c.getId()));
        return "consultations/view";
    }

    private void formData(Model model, Appointment a, ConsultationForm f, boolean editing) {
        model.addAttribute("form", f);
        model.addAttribute("appointment", a);
        model.addAttribute("patient", a.getPatient());
        model.addAttribute("editing", editing);
        model.addAttribute("history", consultationRepo.findByPatientIdOrderByCreatedAtDesc(a.getPatient().getId()).stream()
                .filter(c -> !c.getAppointment().getId().equals(a.getId())).limit(5).collect(Collectors.toList()));
        model.addAttribute("medicines", pharmacy.activeMedicines());
        model.addAttribute("labTests", lab.activeTests());
        model.addAttribute("priorities", Priority.values());
    }
}
