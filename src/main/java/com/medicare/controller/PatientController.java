package com.medicare.controller;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@Controller
@RequestMapping("/patients")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
public class PatientController {
    private final PatientService patients;
    private final AppointmentService appointments;
    private final CurrentUserService currentUser;
    private final AuditService audit;
    private final PatientProfileLoader loader;

    public PatientController(PatientService patients, AppointmentService appointments, CurrentUserService currentUser,
                             AuditService audit, PatientProfileLoader loader) {
        this.patients = patients;
        this.appointments = appointments;
        this.currentUser = currentUser;
        this.audit = audit;
        this.loader = loader;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "all") String status,
                       @RequestParam(defaultValue = "recent") String sort, @RequestParam(defaultValue = "0") int page, Model model) {
        Boolean active = status.equals("active") ? Boolean.TRUE : status.equals("inactive") ? Boolean.FALSE : null;
        Sort s = sort.equals("name") ? Sort.by("fullName").ascending() : Sort.by("registeredAt").descending();
        model.addAttribute("page", patients.search(q, active, PageRequest.of(Math.max(page, 0), 10, s)));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("sort", sort);
        return "patients/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String newForm(Model model) {
        model.addAttribute("form", new PatientForm());
        model.addAttribute("genders", Gender.values());
        return "patients/form";
    }

    @PostMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String create(@Valid @ModelAttribute("form") PatientForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("genders", Gender.values());
            return "patients/form";
        }
        Patient p = patients.register(form);
        ra.addFlashAttribute("success", "Patient registered with ID " + p.getPatientCode() + ".");
        return "redirect:/patients/" + p.getId();
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String editForm(@PathVariable Long id, Model model) {
        Patient p = patients.get(id);
        model.addAttribute("form", patients.toForm(p));
        model.addAttribute("patient", p);
        model.addAttribute("genders", Gender.values());
        return "patients/form";
    }

    @PostMapping("/{id}/edit")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") PatientForm form, BindingResult br,
                         Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("patient", patients.get(id));
            model.addAttribute("genders", Gender.values());
            return "patients/form";
        }
        patients.update(id, form);
        ra.addFlashAttribute("success", "Patient details updated.");
        return "redirect:/patients/" + id;
    }

    @PostMapping("/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        patients.toggleActive(id);
        ra.addFlashAttribute("success", "Patient status changed.");
        return "redirect:/patients/" + id;
    }

    @GetMapping("/{id}")
    public String profile(@PathVariable Long id, Model model) {
        Patient p = patients.getAuthorized(id);
        User u = currentUser.getUser();
        boolean clinical = u.getRole() == Role.ADMIN || u.getRole() == Role.DOCTOR;
        boolean billing = u.getRole() == Role.ADMIN || u.getRole() == Role.RECEPTIONIST;
        model.addAttribute("patient", p);
        model.addAttribute("showClinical", clinical);
        model.addAttribute("showBilling", billing);
        loader.load(p, clinical, billing, model);
        if (u.getRole() == Role.ADMIN) audit.log("PATIENT_PROFILE_VIEWED", "Patient", p.getId(), "Admin opened full profile");
        return "patients/profile";
    }
}
