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
public class DoctorController {
    private final DoctorService doctors;
    private final DepartmentService departments;
    private final AppointmentService appointments;
    private final CurrentUserService currentUser;

    public DoctorController(DoctorService doctors, DepartmentService departments, AppointmentService appointments, CurrentUserService currentUser) {
        this.doctors = doctors;
        this.departments = departments;
        this.appointments = appointments;
        this.currentUser = currentUser;
    }

    @GetMapping("/doctors")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long departmentId,
                       @RequestParam(defaultValue = "cards") String view, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", doctors.search(q, departmentId, PageRequest.of(Math.max(page, 0), 9, Sort.by("id"))));
        model.addAttribute("departments", departments.all());
        model.addAttribute("q", q);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("view", view);
        return "doctors/list";
    }

    @GetMapping("/doctors/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String newForm(Model model) {
        DoctorForm f = new DoctorForm();
        f.setAvailableDays(new ArrayList<>(List.of("MON", "TUE", "WED", "THU", "FRI")));
        model.addAttribute("form", f);
        formData(model);
        return "doctors/form";
    }

    @PostMapping("/doctors/new")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") DoctorForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) { formData(model); return "doctors/form"; }
        Doctor d = doctors.create(form);
        ra.addFlashAttribute("success", "Doctor " + d.getName() + " added.");
        return "redirect:/doctors/" + d.getId();
    }

    @GetMapping("/doctors/{id}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String editForm(@PathVariable Long id, Model model) {
        Doctor d = doctors.get(id);
        model.addAttribute("form", doctors.toForm(d));
        model.addAttribute("doctor", d);
        formData(model);
        return "doctors/form";
    }

    @PostMapping("/doctors/{id}/edit")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DoctorForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) { model.addAttribute("doctor", doctors.get(id)); formData(model); return "doctors/form"; }
        doctors.update(id, form);
        ra.addFlashAttribute("success", "Doctor profile updated.");
        return "redirect:/doctors/" + id;
    }

    @PostMapping("/doctors/{id}/toggle")
    @PreAuthorize("hasRole('ADMIN')")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        doctors.toggleActive(id);
        ra.addFlashAttribute("success", "Doctor status changed.");
        return "redirect:/doctors/" + id;
    }

    @GetMapping("/doctors/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String profile(@PathVariable Long id, Model model) {
        Doctor d = doctors.get(id);
        LocalDate today = LocalDate.now();
        List<Appointment> upcoming = appointments.calendar(today.minusDays(30), today.plusDays(60), d.getId(), null);
        model.addAttribute("doctor", d);
        model.addAttribute("appointments", upcoming);
        model.addAttribute("totalAppointments", upcoming.size());
        model.addAttribute("completed", upcoming.stream().filter(a -> a.getStatus() == AppointmentStatus.COMPLETED).count());
        model.addAttribute("cancelled", upcoming.stream().filter(a -> a.getStatus() == AppointmentStatus.CANCELLED).count());
        model.addAttribute("patientCount", upcoming.stream().map(a -> a.getPatient().getId()).distinct().count());
        model.addAttribute("days", List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"));
        return "doctors/profile";
    }

    // ------------------------------ doctor's own schedule
    @GetMapping("/my-schedule")
    @PreAuthorize("hasRole('DOCTOR')")
    public String schedule(Model model) {
        Doctor d = currentUser.getDoctor();
        model.addAttribute("doctor", d);
        model.addAttribute("days", List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"));
        model.addAttribute("availabilities", DoctorAvailability.values());
        return "doctors/schedule";
    }

    @PostMapping("/my-schedule")
    @PreAuthorize("hasRole('DOCTOR')")
    public String saveSchedule(@RequestParam(required = false) List<String> availableDays,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime startTime,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime endTime,
                               @RequestParam int slotMinutes, @RequestParam DoctorAvailability availability, RedirectAttributes ra) {
        doctors.updateSchedule(currentUser.getDoctor(), availableDays, startTime, endTime, slotMinutes, availability);
        ra.addFlashAttribute("success", "Schedule updated.");
        return "redirect:/my-schedule";
    }

    private void formData(Model model) {
        model.addAttribute("departments", departments.active());
    }
}
